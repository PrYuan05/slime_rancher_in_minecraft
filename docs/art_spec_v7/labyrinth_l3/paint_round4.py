"""#91 round 4: the warp portal's upright SR2-style gate, and the lamp bloom's block model rebuilt to match its GPU plant.

User (relayed): 「傳送台和 SR2 不一樣就修一下 燈花兩個樣子不一致 把它改的像GPU花」.

Material Briefs
---------------
Warp gate (labyrinth_warp_arch.png 128x128 atlas, labyrinth_warp_arch_swirl.png 64x64 x 8 frames; 16 texels/block)
1. SR2's Grey Labyrinth teleporter (docs/sr2_recon/frames/gl_27700.jpg): an upright door of light between two stone
   columns, under a lintel and a stepped crown with a glowing keystone; it stands on the 3x3 lilac dais of round 3.
2. Dressed lilac stone (matte, 2-4 px clusters, narrow value span, coursed joints every 6 px, fluted column shafts),
   an indigo inner door frame one step darker, and the self-lit parts (keystone, door light) in the pads' cyan-violet.
   One main hue (lilac/violet), the cyan only in the light: 80% muted stone / 20% glow.
3. Real: a classical aedicule (two columns carrying a lintel round a doorway) and a Romanesque stepped round arch;
   the door light like a whirlpool seen face-on.
4. Vanilla: block/chiseled_stone_bricks.png and block/stone_bricks.png (course height, 1 px joints, bevel),
   block/end_portal_frame_side.png (frame proportions); the round-3 pads' STONE / INDIGO ramps so gate and dais match.

Lamp bloom (labyrinth_lamp_bloom_parts.png 32x32 atlas; labyrinth_lamp_bloom_open.png 16x16 item sprite)
1. The Waterworks glow plant; the block model (GPU grass off) must look like the GPU plant (FlowerPatches.lamp):
   a 10 px teal stem with two leaf pairs, a small folded violet bud with a cyan tip, opening into a lilac tulip cup
   about 8 px across round a glowing cyan heart.
2. Waxy petals (satin, low contrast, lighter toward the tips, darker underneath), self-lit heart and bud tip only.
3. Real: a tulip (closed bud, open cup); a bioluminescent fungus for the heart.
4. Vanilla: block/torchflower.png and block/pink_petals model (small flower proportions on a thin stem); colours are
   the GPU plant's own (0xB894EC / 0x9A78E0 petals, 0x6A48B8 inner cup, 0x9CF6F4 heart, 0x3F7A84 stem, 0x5238A0 bud).

Backups: .texture_backups/2026-12-12_labyrinth_round4/. Run from the project root: python -I <this file>.
"""
import json
import math
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
A = ROOT / 'src/main/resources/assets/mcslime'
TEX = A / 'textures/block'
MOD = A / 'models/block'
BS = A / 'blockstates'
PREV = Path(__file__).resolve().parent
CLEAR = (0, 0, 0, 0)


def hx(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)


def ramp(cols, t):
    t = max(0.0, min(0.999, t))
    x = t * (len(cols) - 1)
    i = int(x)
    return cols[i] if x - i < 0.5 else cols[i + 1]


def h2(x, y, s=0):
    v = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFF) / 65535.0


def save_json(path, data):
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


class Atlas:
    """Shelf packer: every face gets its own rect (1 px apart), 1 texel per model unit. Faces are queued by element()
    and packed tallest first by pack(), which also paints them."""

    def __init__(self, size):
        self.size, self.x, self.y, self.row = size, 0, 0, 0
        self.img = Image.new('RGBA', (size, size), CLEAR)
        self.queue = []

    def take(self, w, h):
        w, h = int(math.ceil(w)), int(math.ceil(h))
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row + 1, 0
        if self.y + h > self.size:
            raise ValueError(f'atlas {self.size} full')
        r = (self.x, self.y, w, h)
        self.x += w + 1
        self.row = max(self.row, h)
        return r

    def uv(self, r, fw, fh):
        k = 16 / self.size
        return [round(r[0] * k, 4), round(r[1] * k, 4), round((r[0] + fw) * k, 4), round((r[1] + fh) * k, 4)]

    def pack(self):
        for (face_json, fw, fh, paint) in sorted(self.queue, key=lambda q: (-math.ceil(q[2]), -q[1])):
            r = self.take(fw, fh)
            paint(self.img, r)
            face_json['uv'] = self.uv(r, fw, fh)
        self.queue = []


FACE_DIMS = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}


def element(atlas, frm, to, painter, tex='#t', skip=(), rot=None, faces_rot=None, emissive=False, swap=()):
    """A box with every face (but `skip`) on its own atlas rect, painted by painter(img, rect, face, frm, to)."""
    faces = {}
    for f, (a, b) in FACE_DIMS.items():
        if f in skip:
            continue
        fw, fh = to[a] - frm[a], to[b] - frm[b]
        if fw <= 0 or fh <= 0:
            continue
        if f in swap:          # a face turned 90 degrees samples a rect the other way round
            fw, fh = fh, fw
        faces[f] = {'uv': None, 'texture': tex}
        atlas.queue.append((faces[f], fw, fh, lambda img, r, f=f: painter(img, r, f, frm, to)))
        if faces_rot and f in faces_rot:
            faces[f]['rotation'] = faces_rot[f]
    e = {'from': frm, 'to': to, 'faces': faces}
    if rot:
        e['rotation'] = rot
    if emissive:
        e['light_emission'] = 15
        e['shade'] = False
    return e


# ------------------------------------------------------------------------------------------ warp gate

STONE = [hx(0x6E6488), hx(0x7E7498), hx(0x8C82A6), hx(0x9A90B2), hx(0xA89EBE), hx(0xB8AECC)]
INDIGO = [hx(0x231C48), hx(0x2E2560), hx(0x3A3074), hx(0x4A3E8A), hx(0x5C4FA0)]
GLOW = [hx(0x3FC6D8), hx(0x6FE2EA), hx(0x9CF6F4), hx(0xD8FFFC)]
RING = [hx(0x8A4CE0), hx(0xA86CF0), hx(0xC896FA), hx(0xE6C8FF)]


def stone(course=6, joints=True, flute=False, base=0.5, seed=0):
    def paint(img, r, face, frm, to):
        x0, y0, w, h = r
        vertical = face not in ('up', 'down')
        a_axis = FACE_DIMS[face][0]
        for j in range(h):
            for i in range(w):
                wy = (to[1] - j - 0.5) if vertical else to[1]
                along = frm[a_axis] + i
                k = base + 0.16 * (h2(int(along) // 2, int(wy * 2) // 3, 50 + seed) - 0.5) \
                    + 0.08 * (h2(int(along), int(wy * 3), 51 + seed) - 0.5)
                if vertical:
                    k += 0.05 * (1 - j / max(1, h - 1)) - 0.03       # faint top light
                    if j == 0:
                        k += 0.12                                     # the top edge's bevel
                    if flute:
                        k += [-0.16, 0.10, 0.04, -0.12, 0.06, 0.0][i % 6] if w > 4 else [-0.14, 0.10, 0.02, -0.12][i % 4]
                    elif joints:
                        cy = math.floor(wy)
                        if cy % course == 0:
                            k -= 0.28                                 # bed joint
                        elif (int(along) + (cy // course % 2) * 5) % 10 == 0:
                            k -= 0.22                                 # head joint, staggered
                else:
                    k += 0.12 if face == 'up' else -0.12
                    if i in (0, w - 1) or j in (0, h - 1):
                        k += 0.06 if face == 'up' else -0.04
                img.putpixel((x0 + i, y0 + j), ramp(STONE, k))
    return paint


def indigo(seed=0):
    def paint(img, r, face, frm, to):
        x0, y0, w, h = r
        for j in range(h):
            for i in range(w):
                k = 0.5 + 0.18 * (h2(i // 2 + frm[0], j // 2 + int(frm[1]), 60 + seed) - 0.5)
                if face not in ('up', 'down') and (i in (0, w - 1)):
                    k += 0.2                                          # a lighter edge where the frame turns
                if face == 'up':
                    k += 0.15
                if face == 'down':
                    k -= 0.1
                img.putpixel((x0 + i, y0 + j), ramp(INDIGO, k))
    return paint


def gem(img, r, face, frm, to):
    x0, y0, w, h = r
    for j in range(h):
        for i in range(w):
            u, v = (i + 0.5) / w - 0.5, (j + 0.5) / h - 0.5
            k = 0.55 - 0.9 * (u + v) * 0.5 - 0.4 * max(abs(u), abs(v))
            img.putpixel((x0 + i, y0 + j), ramp(GLOW, k))


DOOR = (-5, -15, 21, 18)     # the door light's plane: x -5..21, y -15..18 (26 x 33 texels)


def gate_models():
    atlas = Atlas(128)
    els = []
    on_floor = ('down',)
    for side, (xa, xb) in (('w', (-16, -10)), ('e', (26, 32))):
        sx = (xa + 1, xb - 1)
        els.append(element(atlas, [xa, -16, 4], [xb, -11, 12], stone(joints=False, base=0.42, seed=1), skip=on_floor))   # base
        els.append(element(atlas, [sx[0], -11, 5], [sx[1], 15, 11], stone(flute=True, base=0.55, seed=2), skip=('up', 'down')))
        els.append(element(atlas, [xa, 15, 4], [xb, 18, 12], stone(joints=False, base=0.6, seed=3)))   # capital
    els.append(element(atlas, [-16, 18, 4], [32, 22, 12], stone(course=4, base=0.52, seed=4)))         # lintel
    for (a, b, y0, y1, sd) in ((-8, 24, 22, 25, 5), (-2, 18, 25, 28, 6), (4, 12, 28, 30, 7)):      # stepped crown
        els.append(element(atlas, [a, y0, 5], [b, y1, 11], stone(course=3, joints=False, base=0.56, seed=sd), skip=('down',)))
    # the indigo door frame: jambs and a stepped round top
    for (a, b, y0, y1) in ((-8, -5, -16, 10), (21, 24, -16, 10), (-7, -2, 10, 14), (18, 23, 10, 14),
                           (-4, 3, 14, 18), (13, 20, 14, 18)):
        els.append(element(atlas, [a, y0, 5], [b, y1, 11], indigo(a + y0), skip=on_floor if y0 == -16 else ()))
    # the keystone gem on the lintel, self-lit
    els.append(element(atlas, [6, 19, 3], [10, 23, 13], gem, emissive=True))
    # the door of light (animated swirl, both sides)
    sw = {'uv': [0, 0, round(26 * 16 / 64, 4), round(33 * 16 / 64, 4)], 'texture': '#s'}
    els.append({'from': [DOOR[0], DOOR[1], 8], 'to': [DOOR[2], DOOR[3], 8], 'shade': False, 'light_emission': 15,
                'faces': {'north': dict(sw), 'south': dict(sw)}})
    arch = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
            'textures': {'t': 'mcslime:block/labyrinth_warp_arch', 's': 'mcslime:block/labyrinth_warp_arch_swirl',
                         'particle': 'mcslime:block/labyrinth_warp_arch'},
            'elements': els}
    atlas.pack()
    pillar = {'textures': {'particle': 'mcslime:block/labyrinth_warp_arch'}}
    return atlas.img, arch, pillar


def door_swirl(frames=8):
    """A 26 x 33 oval of light in each 64 x 64 frame: violet spiral arms round a cyan-white core, a bright lilac rim."""
    cols = [(52, 34, 120), (92, 60, 184), (140, 100, 232), (186, 150, 246), (150, 226, 242), (226, 252, 255)]
    sheet = Image.new('RGBA', (64, 64 * frames), CLEAR)
    cx, cy, rx, ry = 13, 16.5, 13, 16.5
    for f in range(frames):
        ph = f * 2 * math.pi / frames
        for y in range(33):
            for x in range(26):
                u, v = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
                if y + 0.5 > cy:            # the door's bottom is flat-ish: a tall oval narrowing only at the top
                    v *= 0.55
                r = math.hypot(u, v)
                if r >= 1.0:
                    continue
                a = math.atan2(v, u)
                arm = 0.5 + 0.5 * math.cos(3 * a + 6.0 * r - ph)
                core = max(0.0, 1 - r / 0.38)
                k = 0.12 + 0.5 * arm * (1 - r) + 0.95 * core
                if r > 0.86:
                    k = 0.62 + 0.2 * arm                              # the bright rim
                c = cols[min(len(cols) - 1, int(k * len(cols)))]
                alpha = 255 if r > 0.86 or core > 0 else int(190 + 60 * arm)
                sheet.putpixel((x, f * 64 + y), c + (alpha,))
    return sheet


# ------------------------------------------------------------------------------------------ lamp bloom

STEM = [hx(0x24485A), hx(0x2E5A6E), hx(0x3F7A84), hx(0x4E8C8E)]
LEAF = [hx(0x2E5A6E), hx(0x3F7A84), hx(0x4E8C8E), hx(0x5E9E9A)]
PETAL = [hx(0x6A48B8), hx(0x8662CC), hx(0x9A78E0), hx(0xB894EC), hx(0xCCA6F2)]
CUP = [hx(0x52389E), hx(0x6A48B8), hx(0x8662CC)]
BUD = [hx(0x2E2060), hx(0x3E2A78), hx(0x5238A0), hx(0x6A48B8), hx(0x8662CC)]
HEART = [hx(0x6FE2EA), hx(0x9CF6F4), hx(0xD8FFFC)]


def pointed(paint):
    """A petal / leaf with a pointed tip: row 0 keeps only its middle texel(s), the cutout clips the rest."""
    def p(img, r, face, frm, to):
        paint(img, r, face, frm, to)
        x0, y0, w, h = r
        for i in range(w):
            if w >= 3 and i not in (w // 2, (w - 1) // 2):
                img.putpixel((x0 + i, y0), CLEAR)
    return p


def flat(cols, base, seed, along=None):
    """Plain waxy fill; along='tip' lightens toward row 0 (the tip), 'up' lightens the top rows."""
    def paint(img, r, face, frm, to):
        x0, y0, w, h = r
        for j in range(h):
            for i in range(w):
                k = base + 0.12 * (h2(i, j, seed) - 0.5)
                if along == 'tip':
                    k += 0.35 * (1 - j / max(1, h - 1)) - 0.12
                    if face == 'down':
                        k -= 0.3
                elif face == 'up':
                    k += 0.15
                elif face == 'down':
                    k -= 0.2
                img.putpixel((x0 + i, y0 + j), ramp(cols, k))
    return paint


def plate(atlas, d, base_r, width, length, y0, tilt, painter, c=8):
    """A flat leaf / petal pointing north/south/east/west from radius base_r round (c, c), tilted up by tilt."""
    hw = width / 2
    if d == 'n':
        frm, to, origin, axis, ang = [c - hw, y0, c - base_r - length], [c + hw, y0, c - base_r], [c, y0, c - base_r], 'x', tilt
        fr = {'down': 180}
    elif d == 's':
        frm, to, origin, axis, ang = [c - hw, y0, c + base_r], [c + hw, y0, c + base_r + length], [c, y0, c + base_r], 'x', -tilt
        fr = {'up': 180}
    elif d == 'e':
        frm, to, origin, axis, ang = [c + base_r, y0, c - hw], [c + base_r + length, y0, c + hw], [c + base_r, y0, c], 'z', tilt
        fr = {'up': 90, 'down': 90}
    else:
        frm, to, origin, axis, ang = [c - base_r - length, y0, c - hw], [c - base_r, y0, c + hw], [c - base_r, y0, c], 'z', -tilt
        fr = {'up': 270, 'down': 270}

    def oriented(img, r, face, f0, t0):
        # painted width x length with the tip on row 0; the face rotation turns it to point outward
        painter(img, (r[0], r[1], int(width), int(length)), face, f0, t0)
    return element(atlas, frm, to, oriented, skip=('north', 'south', 'east', 'west'),
                   rot={'origin': origin, 'axis': axis, 'angle': ang}, faces_rot=fr, swap=('up', 'down') if d in 'ew' else ())


def lamp_models():
    atlas = Atlas(32)
    stem_paint = flat(STEM, 0.55, 1)

    def stem_planes(top):
        out = []
        for ang in (45, -45):
            out.append(element(atlas, [7.5, 0, 8], [8.5, top, 8], stem_paint, tex='#t',
                               skip=('up', 'down', 'east', 'west'), rot={'origin': [8, 8, 8], 'axis': 'y', 'angle': ang}))
        return out

    def leaves():
        return [plate(atlas, 'e', 0.5, 2, 4, 1, 22.5, flat(LEAF, 0.6, 2, 'tip')),
                plate(atlas, 'w', 0.5, 2, 4, 1.5, 22.5, flat(LEAF, 0.6, 3, 'tip')),
                plate(atlas, 'n', 0.5, 2, 3, 2, 22.5, flat(LEAF, 0.4, 4, 'tip')),
                plate(atlas, 's', 0.5, 2, 3, 2.5, 22.5, flat(LEAF, 0.4, 5, 'tip'))]

    # open: four petals tilted up round a small inner cup and the glowing heart (GPU: 5 + 5 petals, same span)
    open_els = stem_planes(10) + leaves()
    for i, d in enumerate('nsew'):
        open_els.append(plate(atlas, d, 1.5, 3, 5, 10, 45, pointed(flat(PETAL, 0.62, 10 + i, 'tip'))))
    open_els.append(element(atlas, [6.5, 10, 6.5], [9.5, 11, 9.5], flat(CUP, 0.5, 20), skip=('down',)))
    open_els.append(element(atlas, [7.5, 10.5, 7.5], [8.5, 11.5, 8.5], lambda img, r, f, a, b: [img.putpixel((r[0] + i, r[1] + j),
                    HEART[2 if f == 'up' and (i + j) % 2 == 0 else 1 if f == 'up' else 0]) for j in range(r[3]) for i in range(r[2])],
                            skip=('down',), emissive=True))
    # bud: a folded violet bud on the same stem, a cyan tip that glows a little
    bud_els = stem_planes(10) + leaves()
    bud_els.append(element(atlas, [7, 10, 7], [9, 13, 9], flat(BUD, 0.5, 30, None)))
    bud_els.append(element(atlas, [7.5, 13, 7.5], [8.5, 14, 8.5], lambda img, r, f, a, b: [img.putpixel((r[0] + i, r[1] + j),
                   HEART[1 if f == 'up' else 0]) for j in range(r[3]) for i in range(r[2])], skip=('down',), emissive=True))

    atlas.pack()

    def model(els):
        return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                'textures': {'t': 'mcslime:block/labyrinth_lamp_bloom_parts', 'particle': 'mcslime:block/labyrinth_lamp_bloom_parts'},
                'elements': els}
    return atlas.img, model(bud_els), model(open_els)


def lamp_item():
    """16x16 icon of the open tulip, front view, in the GPU plant's colours."""
    img = Image.new('RGBA', (16, 16), CLEAR)
    for y in range(8, 16):
        img.putpixel((7, y), STEM[2 if y % 3 else 1])
        img.putpixel((8, y), STEM[1])
    for (x, y, k) in ((4, 12, 2), (5, 12, 2), (5, 13, 1), (6, 13, 1), (3, 11, 3),
                      (11, 11, 3), (10, 12, 2), (9, 12, 1), (9, 13, 1), (12, 10, 2)):
        img.putpixel((x, y), LEAF[k])
    # cup: outer petals left/right curving up, a middle petal in front, tips light
    rows = {2: [(3, 4), (11, 12)], 3: [(3, 5), (7, 8), (10, 12)], 4: [(3, 12)], 5: [(3, 12)], 6: [(4, 11)], 7: [(5, 10)]}
    for y, spans in rows.items():
        for (a, b) in spans:
            for x in range(a, b + 1):
                k = 0.85 - (y - 2) * 0.12 + 0.06 * (h2(x, y, 7) - 0.5)
                if x in (6, 9) and y >= 4:
                    k -= 0.25                       # where the petals overlap
                img.putpixel((x, y), ramp(PETAL, k))
    for (x, y, k) in ((7, 4, 2), (8, 4, 1), (7, 5, 1), (8, 5, 0)):
        img.putpixel((x, y), HEART[k])
    return img


# ------------------------------------------------------------------------------------------ main

def main():
    atlas, arch, pillar = gate_models()
    atlas.save(TEX / 'labyrinth_warp_arch.png')
    door_swirl().save(TEX / 'labyrinth_warp_arch_swirl.png')
    (TEX / 'labyrinth_warp_arch_swirl.png.mcmeta').write_text(
        json.dumps({'animation': {'frametime': 3}}, indent=2) + '\n', encoding='utf-8')
    save_json(MOD / 'labyrinth_warp_arch.json', arch)
    save_json(MOD / 'labyrinth_warp_arch_pillar.json', pillar)
    variants = {}
    for d, y in (('north', 0), ('south', 0), ('east', 90), ('west', 90)):
        variants[f'facing={d},part=arch'] = {'model': 'mcslime:block/labyrinth_warp_arch', **({'y': y} if y else {})}
        variants[f'facing={d},part=pillar'] = {'model': 'mcslime:block/labyrinth_warp_arch_pillar'}
    save_json(BS / 'labyrinth_warp_arch.json', {'variants': variants})

    parts, bud, bloom = lamp_models()
    parts.save(TEX / 'labyrinth_lamp_bloom_parts.png')
    save_json(MOD / 'labyrinth_lamp_bloom.json', bud)
    save_json(MOD / 'labyrinth_lamp_bloom_open.json', bloom)
    lamp_item().save(TEX / 'labyrinth_lamp_bloom_open.png')
    for stale in ('labyrinth_lamp_bloom.png', 'labyrinth_lamp_bloom_glow.png', 'labyrinth_lamp_bloom_open_glow.png'):
        if (TEX / stale).exists():
            (TEX / stale).unlink()

    # preview
    tiles = [atlas.resize((256, 256), Image.NEAREST), door_swirl(1).crop((0, 0, 26, 33)).resize((104, 132), Image.NEAREST),
             parts.resize((128, 128), Image.NEAREST), lamp_item().resize((128, 128), Image.NEAREST)]
    sheet = Image.new('RGBA', (sum(t.width for t in tiles) + 50, 260), (30, 26, 40, 255))
    x = 10
    for t in tiles:
        sheet.alpha_composite(t, (x, 2))
        x += t.width + 10
    sheet.save(PREV / 'round4_preview.png')


if __name__ == '__main__':
    main()
