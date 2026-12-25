"""Labyrinth waterworks swirl medallion (labyrinth_swirl_medallion), method H (tools/ssbrush_baker.py).

Not in use since 2026-12-25: the medallion comes from docs/art_spec_v7/labyrinth/build_ornaments.py; --write here would put the old one back.

Material brief
  1. Identity: the round relief plaques on the waterworks walls of the Grey Labyrinth (SR2 footage RPOdy1XP2WI 7:41:05
     and 7:41:09, beside the pipe outlet and the waterfalls): a scalloped disc, a raised ring with a spiral groove and a
     round boss in the middle, dark verdigris teal-green against the lilac stone.
  2. Surface: cast, weathered bronze gone green (verdigris): matte, soft value range, lighter on raised edges, the
     grooves one or two steps darker.
  3. Real-world analogue: verdigris bronze rosettes / patinated copper door bosses; a fossil ammonite spiral.
  4. Vanilla anchors: block/oxidized_copper.png and oxidized_cut_copper.png (patina palette and soft contrast), and
     chiseled stone relief logic (raised edge lit, groove dark). Shape: stepped 14 px disc like a vanilla shield boss.

Geometry (north-facing, back against the wall at z = 16): a 14 px stepped disc plate 1 px deep, a 9 px raised ring
1 px proud of it, a 4 px boss 1 px proud of the ring. Painted from world coordinates (polar around the disc centre).
Outputs models/block/labyrinth_swirl_medallion.json + textures/block/labyrinth_swirl_medallion.png, and the item sprite
textures/item/labyrinth_swirl_medallion.png = the front view of the same texels (14x14 in a 16x16 canvas).

Run from the repo root: python -I docs/art_spec_v7/labyrinth_entry/build_swirl_medallion.py [--write]
"""
import datetime
import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/labyrinth_entry'
WRITE = '--write' in sys.argv
NAME = 'labyrinth_swirl_medallion'
B = 'mcslime:block/'

MATS = {'verd': vp.Mat('#335f56', 0.09, rim=False, up=0.06, down=0.06, ground=False, n=6)}

# (x1, y1, z1, x2, y2, z2): non-overlapping bands so no two front faces share a plane over the same pixels
PLATE = [(4, 1, 15, 12, 2, 16), (2, 2, 15, 14, 4, 16), (1, 4, 15, 15, 12, 16), (2, 12, 15, 14, 14, 16), (4, 14, 15, 12, 15, 16)]
RING = [(6, 3, 14, 10, 4, 15), (4, 4, 14, 12, 6, 15), (3, 6, 14, 13, 10, 15), (4, 10, 14, 12, 12, 15), (6, 12, 14, 10, 13, 15)]
BOSS = [(7, 6, 13, 9, 7, 14), (6, 7, 13, 10, 9, 14), (7, 9, 13, 9, 10, 14)]
CX, CY = 8.0, 8.0


def element(b):
    return {'from': list(b[:3]), 'to': list(b[3:]), 'faces': {f: {'texture': '#verd'} for f in sb.FACES}}


def relief_steps(cv):
    """Extra colour steps from the disc's polar coordinates: lit upper-left rims, a groove ring on the plate, a
    two-turn spiral groove on the ring, a lit boss."""
    x, y, z = cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]
    dx, dy = x - CX, y - CY
    r = np.hypot(dx, dy)
    th = np.arctan2(dy, -dx)                       # seen from the front (-Z), x runs right to left
    front = cv.nrm[..., 2] < -0.5
    side = ~front
    steps = np.zeros(r.shape, np.int32)
    plate, ring, boss = z > 14.9, (z > 13.9) & (z <= 14.9), z <= 13.9
    steps += np.where(front & plate & (r > 4.6) & (r <= 5.6), -1, 0)          # shadow just outside the ring
    # spiral groove on the ring
    turn = (th / (2 * np.pi) + r / 1.9) % 1.0
    steps += np.where(front & ring & (r > 1.9) & (turn < 0.34), -2, 0)
    steps += np.where(front & ring & (r > 1.9) & (turn >= 0.34) & (turn < 0.55), 1, 0)
    steps += np.where(front & boss, 1, 0)
    # raised edges catch the top-left light, lower-right edges fall into shade
    light = (-dx * -0.6 + dy * 0.8) / np.maximum(r, 1e-6)       # +1 toward the top-left of the front view
    edge = front & (((plate) & (r > 6.0)) | ((ring) & (r > 3.8)) | ((boss) & (r > 1.2)))
    steps += np.where(edge & (light > 0.35), 1, 0)
    steps += np.where(front & plate & (r > 6.0) & (light < -0.45), -1, 0)   # only the outer rim falls into shade
    steps += np.where(side & (cv.nrm[..., 1] > 0.5), 1, 0) + np.where(side & (cv.nrm[..., 1] < -0.5), -1, 0)
    return steps


def bake():
    boxes = PLATE + RING + BOSS
    model = {'parent': 'minecraft:block/block', 'elements': [element(b) for b in boxes]}
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = np.where(cv.mask, 'verd', '')
    vp.paint(cv, keymap, 4117, mats=MATS, extra_steps={'verd': relief_steps(cv)}, ground_y=-999)
    vp.finish(cv, keymap, 4117, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + NAME, removed)
    out['textures']['particle'] = B + NAME
    out['render_type'] = 'minecraft:cutout'
    return out, cv, W, H


def front_view(out, tex):
    """The front (north) faces composited back to front: the item sprite, 1 px margin around the 14 px disc."""
    W = tex.width
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for el in sorted(out['elements'], key=lambda e: -e['from'][2]):
        f = el['faces'].get('north')
        if not f:
            continue
        u0, v0, u1, v1 = [round(c * W / 16) for c in f['uv']]
        crop = tex.crop((min(u0, u1), min(v0, v1), max(u0, u1), max(v0, v1)))
        if u0 > u1:
            crop = crop.transpose(Image.FLIP_LEFT_RIGHT)
        x0, y0, _ = el['from']
        x1, y1, _ = el['to']
        img.alpha_composite(crop, (int(16 - x1), int(16 - y1)))   # north face: u runs from x1 down to x0
    return img


def save_png(img, rel):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    img.resize((img.width * 8, img.height * 8), Image.NEAREST).save(PREVIEW / ('medallion_' + rel.replace('/', '_')))
    if not WRITE:
        return
    path = RES / 'textures' / rel
    if path.exists():
        bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_labyrinth_entry') / rel
        bk.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, bk)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    print('wrote', rel)


def main():
    out, cv, W, H = bake()
    tex = cv.to_image()
    print('texture', W, 'x', H)
    save_png(tex, 'block/' + NAME + '.png')
    sb.render_preview(cv, PREVIEW / 'medallion_views.png', title='swirl medallion')
    save_png(front_view(out, tex), 'item/' + NAME + '.png')
    if WRITE:
        p = RES / 'models/block' / (NAME + '.json')
        p.write_text(json.dumps(out, indent=2) + '\n', encoding='utf-8')
        print('wrote', p)


if __name__ == '__main__':
    main()
