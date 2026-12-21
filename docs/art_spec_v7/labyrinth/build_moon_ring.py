"""Tower B's moon ring (SR2 labyWater_platformMoon_01 on its pedestal), as five block models + item model + texture.

Measured from zoneLabyrinthHub.glb (cellHub_Tower_B / Main Nav, node 8963 and the pieces under it), SR2 metres = blocks:
  ring        outer r 2.18, inner r 1.78, 0.53 thick, centre 3.35 above the room floor, open at the top-right
              (gap about 35-55 degrees from the top), the two ends curl inwards, an axle lug on each side (to r 2.55)
  pedestal    ruinPlanter01 (r 1.54, 0.58 above the floor), labyTrim_ring03 bronze band (r 1.21, 0.71),
              labyPlatform_01 (r 1.07, 0.26-0.99), labyBlock_Cube02 post (0.75 wide, 0.61-1.57)
Frames: play4/seg_003 about 15:14-15:15 (shared notes tower_b_video_frames.jpg): light cool grey stone, warm bronze band.

Blocks (facing north; +x = the facing's clockwise side): part 0 at the base, 1 / 2 one block left / right and two up,
3 / 4 one block left / right and four up. Every element of a part lies within -16..32 of that part's block.
Round pieces are bars turned 22.5 / 45 degrees; nothing shares a plane with an overlapping face (CoplanarFacesTest).

Usage: python -I docs/art_spec_v7/labyrinth/build_moon_ring.py   (writes into src/main/resources/assets/mcslime)
"""
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')
NAME = 'labyrinth_moon_ring'
TEX = 'mcslime:block/' + NAME
PARTS = [(0, 0), (-1, 2), (1, 2), (-1, 4), (1, 4)]       # (right, up) in blocks, as in LabyrinthMoonRingBlock.OFFSETS

YC, R_OUT, R_IN = 54.0, 35.0, 28.5                       # ring centre height and radii, px (16 px = 1 m)
RM, BAND = (R_OUT + R_IN) / 2, R_OUT - R_IN
SEG_L = 2 * R_OUT * math.tan(math.radians(11.25))         # 16 segments meet at the outer edge
GAP = {2}                                                 # the segment at 45 degrees is the opening


def r2(v):
    return round(v, 4)


class Box:
    def __init__(self, frm, to, mat, axis=None, angle=0.0, origin=None, skip=()):
        self.frm, self.to, self.mat, self.axis, self.angle = list(frm), list(to), mat, axis, angle
        self.origin = origin or [(a + b) / 2 for a, b in zip(frm, to)]
        self.skip = set(skip)


def disc(r, y0, y1, mat, skip=('down',)):
    """A round disc (a 16-gon, r across the flats): eight bars through the centre, one every 22.5 degrees, each 2r long
    and one 16-gon side wide (their union is the 16-gon); the tops an eighth of a px apart so no two share a plane."""
    w = r * math.tan(math.radians(11.25))
    out = []
    for i, (long_x, a) in enumerate(((True, 0.0), (True, 22.5), (True, 45.0), (False, -22.5),
                                     (False, 0.0), (False, 22.5), (False, 45.0), (True, -22.5))):
        hx, hz = (r, w) if long_x else (w, r)
        out.append(Box([8 - hx, y0, 8 - hz], [8 + hx, y1 - 0.125 * i, 8 + hz], mat, 'y' if a else None, a, [8, y0, 8], skip))
    return out


def ring():
    out = []
    for k in range(16):
        if k in GAP:
            continue
        th = 22.5 * k                                     # from the top, towards +x
        cx, cy = 8 + RM * math.sin(math.radians(th)), YC + RM * math.cos(math.radians(th))
        z0, z1 = (4.0, 12.0) if k % 2 == 0 else (4.5, 11.5)   # neighbours overlap at the inner edge: not one plane
        a = ((-th + 90) % 180) - 90
        if abs(a) <= 45:
            frm, to, b = [cx - SEG_L / 2, cy - BAND / 2, z0], [cx + SEG_L / 2, cy + BAND / 2, z1], a
        else:
            frm, to, b = [cx - BAND / 2, cy - SEG_L / 2, z0], [cx + BAND / 2, cy + SEG_L / 2, z1], a - 90 if a > 0 else a + 90
        out.append(Box(frm, to, 'stone', 'z' if b else None, b, [cx, cy, 8]))
    for th in (30.0, 60.0):                               # the curled ends, a little proud of the ring's faces
        cx, cy = 8 + (R_IN - 1) * math.sin(math.radians(th)), YC + (R_IN - 1) * math.cos(math.radians(th))
        out.append(Box([cx - 4, cy - 4, 3.5], [cx + 4, cy + 4, 12.5], 'stone'))
        out.append(Box([cx - 4, cy - 4, 3.75], [cx + 4, cy + 4, 12.25], 'stone', 'z', 45.0, [cx, cy, 8]))
    for s in (1, -1):                                     # axle lugs at the sides
        x0, x1 = sorted((8 + s * 33, 8 + s * 40))
        out.append(Box([x0, YC - 4.5, 5], [x1, YC + 4.5, 11], 'stone'))
    return out


def pedestal():
    out = disc(24, 0, 9, 'stone')                          # the planter
    out += disc(19, 0, 11, 'bronze')                       # the bronze band
    out += disc(17, 4, 16, 'stone', skip=('down',))        # the round platform
    out.append(Box([2, 10, 3], [14, 25, 13], 'stone', skip=('down',)))   # the post into the ring
    return out


FACE_AXES = {'north': (0, 1, 2, 0), 'south': (0, 1, 2, 1), 'west': (2, 1, 0, 0), 'east': (2, 1, 0, 1),
             'up': (0, 2, 1, 1), 'down': (0, 2, 1, 0)}


def uv(box, face, seed):
    """Stone faces sample the 48 x 48 stone square, bronze faces the 48 x 16 strip below it (texture 64 px: 1 uv = 4 px)."""
    u_ax, v_ax, _, _ = FACE_AXES[face]
    w = abs(box.to[u_ax] - box.frm[u_ax]) / 4
    h = abs(box.to[v_ax] - box.frm[v_ax]) / 4
    rng = random.Random(seed)
    if box.mat == 'stone':
        w, h = min(w, 12), min(h, 12)
        u0, v0 = rng.uniform(0, 12 - w), rng.uniform(0, 12 - h)
    else:
        w, h = min(w, 12), min(h, 4)
        u0, v0 = rng.uniform(0, 12 - w), 12.0
    return [r2(u0), r2(v0), r2(u0 + w), r2(v0 + h)]


def element(box, dx, dy, seed):
    ox, oy = 16 * dx, 16 * dy
    e = {'from': [r2(box.frm[0] - ox), r2(box.frm[1] - oy), r2(box.frm[2])],
         'to': [r2(box.to[0] - ox), r2(box.to[1] - oy), r2(box.to[2])]}
    if box.axis:
        e['rotation'] = {'angle': box.angle, 'axis': box.axis,
                         'origin': [r2(box.origin[0] - ox), r2(box.origin[1] - oy), r2(box.origin[2])]}
    e['faces'] = {f: {'uv': uv(box, f, seed * 7 + i), 'texture': '#ring'}
                  for i, f in enumerate(('north', 'east', 'south', 'west', 'up', 'down')) if f not in box.skip}
    return e


def fits(box, dx, dy):
    lo = [box.frm[0] - 16 * dx, box.frm[1] - 16 * dy, box.frm[2]]
    hi = [box.to[0] - 16 * dx, box.to[1] - 16 * dy, box.to[2]]
    return all(-16 <= v <= 32 for v in lo + hi)


def assign(boxes):
    parts = [[] for _ in PARTS]
    for b in boxes:
        for p, (dx, dy) in enumerate(PARTS):
            if fits(b, dx, dy):
                parts[p].append(b)
                break
        else:
            raise SystemExit('no part holds %s..%s' % (b.frm, b.to))
    return parts


def model(elements):
    return {'ambientocclusion': False, 'textures': {'particle': TEX, 'ring': TEX}, 'elements': elements}


def item_model(boxes):
    s, cx, cz = 0.175, 8.0, 8.0
    els = []
    for i, b in enumerate(boxes):
        sb = Box([cx + (b.frm[0] - cx) * s, b.frm[1] * s, cz + (b.frm[2] - cz) * s],
                 [cx + (b.to[0] - cx) * s, b.to[1] * s, cz + (b.to[2] - cz) * s], b.mat, b.axis, b.angle,
                 [cx + (b.origin[0] - cx) * s, b.origin[1] * s, cz + (b.origin[2] - cz) * s], b.skip)
        e = element(sb, 0, 0, 900 + i)
        for f, fc in e['faces'].items():                  # keep the full-size texel sampling
            fc['uv'] = uv(b, f, 900 * 7 + i)
        els.append(e)
    m = model(els)
    m['parent'] = 'minecraft:block/block'
    m['display'] = {'gui': {'rotation': [20, 200, 0], 'translation': [0, 1.5, 0], 'scale': [0.9, 0.9, 0.9]},
                    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
                    'fixed': {'rotation': [0, 180, 0], 'scale': [0.9, 0.9, 0.9]}}
    return m


def texture():
    """Light cool grey stone (soft clusters, no lines) and a brushed warm-bronze strip."""
    stone = [(226, 224, 229), (218, 215, 221), (209, 206, 213), (200, 198, 205)]
    bronze = [(169, 135, 98), (142, 108, 82), (124, 92, 74), (112, 81, 68), (95, 66, 60)]
    rng = random.Random(5)
    lat = [[rng.random() for _ in range(16)] for _ in range(16)]
    img = Image.new('RGB', (64, 64))
    px = img.load()
    for y in range(64):
        for x in range(64):
            gx, gy = x / 4, y / 4
            x0, y0 = int(gx) % 16, int(gy) % 16
            fx, fy = gx - int(gx), gy - int(gy)
            a = lat[y0][x0] + (lat[y0][(x0 + 1) % 16] - lat[y0][x0]) * fx
            b = lat[(y0 + 1) % 16][x0] + (lat[(y0 + 1) % 16][(x0 + 1) % 16] - lat[(y0 + 1) % 16][x0]) * fx
            n = a + (b - a) * fy
            if y < 48:
                px[x, y] = stone[1] if n < 0.45 else (stone[2] if n < 0.72 else (stone[0] if n > 0.9 else stone[3]))
            else:
                ly = y - 48
                col = bronze[0] if ly == 0 else (bronze[1] if ly < 3 else (bronze[4] if ly == 15 else bronze[3]))
                if 3 <= ly < 15 and n > 0.6:
                    col = bronze[2]
                px[x, y] = col
    for _ in range(60):                                    # short brushed streaks in the bronze
        x, y, ln = rng.randrange(64), rng.randrange(52, 62), rng.randint(4, 10)
        for d in range(ln):
            px[(x + d) % 64, y] = bronze[2] if px[(x + d) % 64, y] == bronze[3] else px[(x + d) % 64, y]
    return img


def main():
    boxes = pedestal() + ring()
    parts = assign(boxes)
    mdir = os.path.join(ASSETS, 'models', 'block')
    for p, (dx, dy) in enumerate(PARTS):
        els = [element(b, dx, dy, 100 * p + i) for i, b in enumerate(parts[p])]
        with open(os.path.join(mdir, '%s_part%d.json' % (NAME, p)), 'w', encoding='utf-8', newline='\r\n') as f:
            json.dump(model(els), f, indent=2)
            f.write('\n')
        print('part %d: %d elements' % (p, len(els)))
    with open(os.path.join(ASSETS, 'models', 'item', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump(item_model(boxes), f, indent=2)
        f.write('\n')
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for facing, y in rot.items():
        for p in range(len(PARTS)):
            v = {'model': 'mcslime:block/%s_part%d' % (NAME, p)}
            if y:
                v['y'] = y
            variants['facing=%s,part=%d' % (facing, p)] = v
    with open(os.path.join(ASSETS, 'blockstates', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump({'variants': variants}, f, indent=2)
        f.write('\n')
    with open(os.path.join(ASSETS, 'items', NAME + '.json'), 'w', encoding='utf-8', newline='\r\n') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': 'mcslime:item/' + NAME}}, f, indent=2)
        f.write('\n')
    texture().save(os.path.join(ASSETS, 'textures', 'block', NAME + '.png'))


if __name__ == '__main__':
    sys.exit(main())
