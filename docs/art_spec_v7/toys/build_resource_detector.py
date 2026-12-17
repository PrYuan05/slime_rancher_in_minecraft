"""Resource Detector toy (SR2 v1.2), 3D held / ground model, method H (tools/ssbrush_baker.py).

Material brief
  1. Identity: a hand-held gadget the rancher carries to find charged resource nodes (SR2 v1.2 toy,
     docs/reference/slime_rancher_wiki/Toys/slime_toys_sr2/info.md).
  2. Surface: glossy injection-moulded toy plastic: flat colour fields, one or two soft value steps, no grime.
     The lime ball is the small saturated focus; everything else stays a little muted.
  3. Real-world analogue: a 1990s handheld metal detector / walkie-talkie toy (ABS shell, rubber side dials).
  4. Vanilla anchors: item/recovery_compass.png and block/target.png for flat bright plastic with only 2-3 value
     steps per colour; like the other toy3d models, 16 texels per block and the game's face lighting does the
     shading.

Reference, sr2_resource/Assets/Mesh/resourceDetector.glb (the mesh has no texture; its colour zones come from its
UV0 tiles, read with a scratch renderer, and the colours from iconToyResourceDetector.png):
  - width : height : depth = 1.0 : 0.92 : 0.56; rounded box, the bottom-right corner (seen from the front) far
    rounder than the others
  - front and back shells and the top are yellow (#fcdf52); a dark slate band (#42434f) runs round the left,
    right and bottom sides, the yellow shells lapping 1 px onto it
  - front: a recessed screen on the left (pale ring with an X on royal blue), a dark pill with two orange buttons
    on the right, five speaker holes under it
  - each side: a round dark dial near the top (lighter rim, darker hub), vent slats below it
  - back: an orange battery cover with three screws and a notch at the bottom
  - top: an orange ridged collar holding a lime ball on a short neck

Geometry (front = south, +Z), 16 texels per block: body 12 x 11 x 6, antenna to y 16.
Outputs models/item/resource_detector_3d.json + textures/item/toy3d/resource_detector.png.

Run from the repo root: python -I docs/art_spec_v7/toys/build_resource_detector.py [--write]
"""
import datetime
import json
import shutil
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/toys'
WRITE = '--write' in sys.argv
NAME = 'resource_detector'
TEX = 'mcslime:item/toy3d/' + NAME


def mat(base, step=0.08, n=5, extra=()):
    return vp.Mat(base, step, rim=False, up=0.0, down=0.0, ground=False, n=n, extra=list(extra))


MATS = {
    'body': mat('#f8d84e', 0.07),
    'band': mat('#4a4c60', 0.07),
    'screen': mat('#3866e8', 0.09, extra=['#a6d6ff']),
    'orange': mat('#ee9434', 0.08),
    'ball': mat('#c8ee40', 0.08, n=5, extra=['#f2fcc8']),
}

PARTS = [  # (x1, y1, z1, x2, y2, z2) - the material is painted per texel (paint_keys), not per element
    (3, 0, 5, 10, 1, 11),     # 0 bottom row: big rounded bottom-right corner
    (2, 1, 5, 12, 2, 11),     # 1
    (2, 2, 5, 13, 3, 11),     # 2
    (2, 3, 5, 14, 10, 10),    # 3 core (its front is the recessed screen)
    (3, 10, 5, 13, 11, 11),   # 4 top row
    (2, 3, 10, 3, 10, 11),    # 5 front plate left of the screen
    (9, 3, 10, 14, 10, 11),   # 6 front plate right of the screen
    (3, 3, 10, 9, 4, 11),     # 7 front plate under the screen
    (10, 6, 11, 12, 10, 12),  # 8 button pill
    (14, 6, 7, 15, 10, 9),    # 9-10 east dial (two crossed bars = a round 4 px dial)
    (14, 7, 6, 15, 9, 10),
    (1, 6, 7, 2, 10, 9),      # 11-12 west dial
    (1, 7, 6, 2, 9, 10),
    (6, 11, 6, 10, 12, 10),   # 13 collar
    (7, 12, 7, 9, 13, 9),     # 14 neck
    (6, 13, 7, 10, 15, 9),    # 15-17 ball
    (7, 13, 6, 9, 15, 10),
    (7, 15, 7, 9, 16, 9),
]
SCREEN = ['.bbbb.',   # 6 x 6 at x 3..9, y 4..10, row 0 = top
          'bb..bb',
          'b.bb.b',
          'b.bb.b',
          'bb..bb',
          '.bbbb.']


def element(p):
    return {'from': list(p[:3]), 'to': list(p[3:6]), 'faces': {f: {'texture': '#0'} for f in sb.FACES}}


def paint_keys(cv):
    x, y, z = cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]
    nx, ny, nz = cv.nrm[..., 0], cv.nrm[..., 1], cv.nrm[..., 2]
    idx = cv.owner
    key = np.full(cv.owner.shape, 'body', dtype=object)
    # dark band: the sides and bottom between the two 1 px yellow shell rims (top stays yellow)
    side = (np.abs(nz) < 0.5) & ~((ny > 0.5) & (y > 10.5))
    key[side & (z > 6.0) & (z < 10.0) & (idx <= 7)] = 'band'
    key[(idx == 8)] = 'band'                                   # button pill
    key[(idx >= 9) & (idx <= 12)] = 'band'                     # side dials: dark slate like the band (SR2 mesh)
    key[(idx == 13) | (idx == 14)] = 'orange'
    key[idx >= 15] = 'ball'
    # recessed screen: the core's front face
    key[(idx == 3) & (nz > 0.5)] = 'screen'
    # battery cover on the back
    back = (nz < -0.5) & (x > 4) & (x < 12) & (y > 2) & (y < 9)
    key[back] = 'orange'
    return key


def extra_steps(cv, key):
    x, y, z = cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]
    up = cv.nrm[..., 1] > 0.5
    body = np.where(up, 1, 0) + np.where((y < 2.0) & ~up, -1, 0)
    ball = vp.form_steps(cv, vp.sphere_normals(cv, (8.0, 14.0, 8.0)), levels=1, face_weight=0.3)
    dial = np.where(np.hypot(y - 8.0, z - 8.0) < 1.2, -2, 0)                 # dark dial centre
    collar_ridge = np.where((np.abs(cv.nrm[..., 1]) < 0.5) & ((np.floor(x) + np.floor(z)) % 2 == 0), -1, 0)
    orange = np.where(cv.owner <= 7, -1, 0) + np.where(cv.owner == 13, collar_ridge, 0) + np.where(cv.owner == 14, -1, 0)
    band = np.where((cv.owner >= 9) & (cv.owner <= 12), np.where(dial < 0, -1, 1), 0)   # dial: lighter rim, darker hub
    return {'body': body, 'ball': ball, 'orange': orange, 'band': band}


def details(cv, key):
    x, y, z = cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]
    nx, nz = cv.nrm[..., 0], cv.nrm[..., 2]
    fx, fy = np.floor(x), np.floor(y)
    dark = tuple(MATS['band'].ramp()[0])
    # screen: lighter blue top half, then the ring + X
    scr = key == 'screen'
    cv.fill(tuple(MATS['screen'].ramp()[3]), where=scr & (y > 8.0))
    for r, row in enumerate(SCREEN):
        for c, ch in enumerate(row):
            if ch == 'b':
                cv.fill(tuple(vp.rgb('#a6d6ff')), where=scr & (fx == 3 + c) & (fy == 9 - r))
    # buttons on the pill front
    pill = (cv.owner == 8) & (nz > 0.5)
    for by in (8, 6):
        cv.fill(tuple(MATS['orange'].ramp()[3]), where=pill & (fy == by + 1))
        cv.fill(tuple(MATS['orange'].ramp()[2]), where=pill & (fy == by))
    # speaker holes under the pill (SR2 has five; three read cleaner at 16 px)
    front = (nz > 0.5) & (np.abs(z - 11.0) < 0.01)
    holes = np.zeros_like(front)
    for hx, hy in ((11, 4), (10, 2), (12, 2)):
        holes |= (fx == hx) & (fy == hy)
    cv.fill(dark, where=front & holes)
    # vent slats under each dial
    sides = (np.abs(nx) > 0.5) & (cv.owner <= 7)
    cv.fill(dark, where=sides & ((fy == 3) | (fy == 5)) & (z > 6.0) & (z < 10.0))
    # battery cover screws in three of its corners, as on the SR2 mesh (no notch: with it the back read as a face)
    back = (nz < -0.5) & (key == 'orange')
    for sx, sy in ((5, 8), (10, 8), (10, 3)):
        cv.fill(dark, where=back & (fx == sx) & (fy == sy))
    # ball highlight, upper front-left
    ball = key == 'ball'
    fz = np.floor(z)
    hl = ball & (((fx == 7) & (fz == 7) & (cv.nrm[..., 1] > 0.5)) | ((fx == 7) & (fy == 14) & (nz > 0.5))
                 | ((fz == 8) & (fy == 14) & (nx < -0.5)))
    cv.fill(tuple(vp.rgb('#f2fcc8')), where=hl)


def bake():
    model = {'parent': 'minecraft:block/block', 'elements': [element(p) for p in PARTS]}
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    key = paint_keys(cv)
    vp.paint(cv, key, 4417, mats=MATS, extra_steps=extra_steps(cv, key), ground_y=-999)
    for k, m in MATS.items():
        sel = cv.mask & (key == k)
        if sel.any():
            cv.snap_to_palette(list(m.ramp()) + [vp.rgb(e) for e in m.extra], where=sel)
    cv.share_horizontal(seed=4417, where=(key == 'body') | (key == 'band'))
    details(cv, key)   # after the snap: details use exact ramp colours of other materials (dark holes, orange buttons)
    out = sb.write_uvs_back_to_model(model, rects, W, H, TEX, removed)
    out['textures'] = {'toy': TEX, 'particle': 'mcslime:item/' + NAME}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#toy'
    out['texture_size'] = [W, H]
    out['display'] = json.load(open(RES / 'models/item/power_cell_3d.json', encoding='utf-8'))['display']
    # held: turn the screen (south face) toward the player; with the toys' usual 45 deg the camera sees the side band
    for hand in ('firstperson_righthand', 'firstperson_lefthand'):
        out['display'][hand]['rotation'] = [0, -80, 0]
    return out, cv


def main():
    out, cv = bake()
    tex = cv.to_image()
    print('texture', tex.size)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sb.render_preview(cv, PREVIEW / 'resource_detector_views.png', title='resource detector')
    if not WRITE:
        return
    tag = datetime.date.today().isoformat() + '_resource_detector'
    for p in (RES / 'textures/item/toy3d' / (NAME + '.png'), RES / 'models/item' / (NAME + '_3d.json')):
        if p.exists():
            bk = ROOT / '.texture_backups' / tag / p.name
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)
        p.parent.mkdir(parents=True, exist_ok=True)
    tex.save(RES / 'textures/item/toy3d' / (NAME + '.png'))
    (RES / 'models/item' / (NAME + '_3d.json')).write_text(json.dumps(out, indent=2) + '\n', encoding='utf-8', newline='\r\n')
    print('wrote model + texture')


if __name__ == '__main__':
    main()
