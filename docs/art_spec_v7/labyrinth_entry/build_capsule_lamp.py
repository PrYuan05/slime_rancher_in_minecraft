"""Capsule wall lamp (labyrinth_capsule_lamp), method H (tools/ssbrush_baker.py).

Not in use since 2026-12-25: the lamp comes from docs/art_spec_v7/labyrinth/build_ornaments.py; --write here would put the old one back.

Material brief
  1. Identity: the Grey Labyrinth's wall lamps (SR2 footage RPOdy1XP2WI, 9:17:48 t=33468 close-up at frame left,
     7:40:03 t=27603 in an arched niche left of centre, 9:10:07 t=33007 a pair flanking the portal; all gameplay).
     A dark violet arched U-bracket stands off the wall: two thick rails meeting in a rounded top, open at the front,
     a chunky foot block under it. A long salmon crystal (an elongated hexagon, pointed both ends) glows inside it.
  2. Surface: bracket = matte painted metal, dark violet with a pale lilac sheen on its rounded edges; crystal =
     translucent glowing quartz, bright core, warmer rim, full-bright (light_emission 15).
  3. Real-world analogue: a wrought-iron wall sconce bracket holding a rose-quartz / salt-lamp crystal.
  4. Vanilla anchors: block/lantern.png (dark metal frame around a glow, frame shaded by the game light) and
     block/amethyst_cluster.png (crystal facet column: light centre streak, darker edges).

Geometry (north-facing, back against the wall at z = 16), 16 texels per block:
  foot 8x2x6, rails 2 px wide x 5 deep, rounded top in two steps, open at the front and the back (the wall shows
  between rail and crystal points), crystal 4 px wide set 1 px back inside the bracket.
Outputs models/block/labyrinth_capsule_lamp.json + textures/block/labyrinth_capsule_lamp.png and the item sprite
textures/item/labyrinth_capsule_lamp.png (the front view of the same texels).

Run from the repo root: python -I docs/art_spec_v7/labyrinth_entry/build_capsule_lamp.py [--write]
"""
import datetime
import json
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
NAME = 'labyrinth_capsule_lamp'
B = 'mcslime:block/'

MATS = {
    'bracket': vp.Mat('#40345a', 0.085, rim=False, up=0.08, down=0.08, ground=False, n=6, extra=['#a99bc8']),
    'crystal': vp.Mat('#ea6a5e', 0.09, rim=False, up=0.0, down=0.0, ground=False, n=5, extra=['#f39d86']),
}

PARTS = [  # (x1, y1, z1, x2, y2, z2, material)
    (4, 1, 10, 12, 3, 16, 'bracket'),     # foot, the chunkiest part, standing furthest off the wall
    (4, 3, 11, 6, 12, 16, 'bracket'),     # left rail
    (10, 3, 11, 12, 12, 16, 'bracket'),   # right rail
    (5, 12, 11, 7, 13, 16, 'bracket'),    # shoulders of the rounded top
    (9, 12, 11, 11, 13, 16, 'bracket'),
    (6, 13, 11, 10, 15, 16, 'bracket'),   # arched top (2 px thick, like the rails)
    (7, 3, 12, 9, 4, 16, 'crystal'),      # crystal: lower point, body, upper point; set back 1 px inside the bracket
    (6, 4, 12, 10, 11, 16, 'crystal'),
    (7, 11, 12, 9, 13, 16, 'crystal'),
]
CRYSTAL = [i for i, p in enumerate(PARTS) if p[6] == 'crystal']


def element(p):
    return {'from': list(p[:3]), 'to': list(p[3:6]), 'faces': {f: {'texture': '#' + p[6]} for f in sb.FACES}}


def extra_steps(cv, keymap):
    x, y = cv.pos[..., 0], cv.pos[..., 1]
    front = cv.nrm[..., 2] < -0.5
    up = cv.nrm[..., 1] > 0.5
    # bracket: rounded metal along each rail (pseudo-cylinder shading) and a pale sheen on the front edges that face
    # the upper left, like the lilac rim light in the 9:17:48 close-up
    br = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    edge = front & (((x > 11.0) | ((x > 4.0) & (x < 5.0))) & (y > 3) | (y > 14.0))
    br = br + np.where(edge, 1, 0) + np.where(up, 1, 0)
    # crystal: a bright facet streak down the middle, darker rims at the sides and the points
    cx = np.abs(x - 8.0)
    cr = np.where(cx < 1.0, 2, np.where(cx < 1.6, 1, -1))
    cr = cr + np.where((y < 4.0) | (y > 11.0), -1, 0)
    return {'bracket': br, 'crystal': cr}


def bake():
    model = {'parent': 'minecraft:block/block', 'elements': [element(p) for p in PARTS]}
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keys = np.array([PARTS[r.cube.idx][6] for r in cv.rects], dtype=object)
    keymap = np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')
    vp.paint(cv, keymap, 9174, mats=MATS, extra_steps=extra_steps(cv, keymap), ground_y=-999)
    # the hot core: the middle two columns of the crystal front go to the near-white highlight in the upper body
    hot = (keymap == 'crystal') & (cv.nrm[..., 2] < -0.5) & (np.abs(cv.pos[..., 0] - 8.0) < 1.0) \
        & (cv.pos[..., 1] > 6.0) & (cv.pos[..., 1] < 9.0)
    cv.fill(tuple(vp.rgb('#ffd8c2')), where=hot)
    vp.finish(cv, keymap, 9174, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + NAME, removed)
    out['textures']['particle'] = B + NAME
    out['render_type'] = 'minecraft:cutout'
    out['ambientocclusion'] = False
    for i in CRYSTAL:
        out['elements'][i]['light_emission'] = 15
    return out, cv


def front_view(out, tex):
    W = tex.width
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for el in sorted(out['elements'], key=lambda e: -e['from'][2]):
        f = el['faces'].get('north')
        if not f:
            continue
        u0, v0, u1, v1 = [round(c * W / 16) for c in f['uv']]
        crop = tex.crop((min(u0, u1), min(v0, v1), max(u0, u1), max(v0, v1)))
        x1, y1 = el['to'][0], el['to'][1]
        img.alpha_composite(crop, (int(16 - x1), int(16 - y1)))
    return img


def save_png(img, rel):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    img.resize((img.width * 8, img.height * 8), Image.NEAREST).save(PREVIEW / ('lamp_' + rel.replace('/', '_')))
    if not WRITE:
        return
    path = RES / 'textures' / rel
    if path.exists():
        bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_labyrinth_entry_lamp_v2') / rel
        bk.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, bk)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    print('wrote', rel)


def main():
    out, cv = bake()
    tex = cv.to_image()
    print('texture', tex.size)
    save_png(tex, 'block/' + NAME + '.png')
    sb.render_preview(cv, PREVIEW / 'lamp_views.png', title='capsule lamp v2')
    save_png(front_view(out, tex), 'item/' + NAME + '.png')
    if WRITE:
        p = RES / 'models/block' / (NAME + '.json')
        bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_labyrinth_entry_lamp_v2') / 'models' / p.name
        bk.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(p, bk)
        p.write_text(json.dumps(out, indent=2) + '\n', encoding='utf-8')
        print('wrote', p)


if __name__ == '__main__':
    main()
