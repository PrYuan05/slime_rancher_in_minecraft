"""Grey Labyrinth Portal (SR2 gadget), placed block model, method H (tools/ssbrush_baker.py).

Material brief
  1. Identity: a player-built one-way telepad that hacks the ancient warp network to reach the Grey Labyrinth
     (docs/reference/slime_rancher_wiki/Gadgets/grey_labyrinth_portal/info.md). Stands on any ground outside the
     labyrinth; the ring and warp sphere over it are PlayerTeleporterRenderer's (palette 9).
  2. Surface: painted gadget metal and glass: flat fields, one or two soft value steps, no grime. The cyan hub glow
     and the destination screen are the small saturated focus; the plates stay dark and muted.
  3. Real-world analogue: a sci-fi landing pad / helipad stencil (dark steel plates with a lattice of welded
     triangles) beside a small kiosk display.
  4. Vanilla anchors: block/lodestone.png (dark metal top with a lighter rim), block/tinted_glass.png (a glass
     panel framed by a 1 px darker edge).

Reference: sr2_resource/Assets/PrefabHierarchyObject/gadgetTeleportZoneLabyrinth.glb (NOT gadgetTeleportGrey, which is
the grey two-way teleporter). Its pad is mesh_telepadOneWay at 1.75x: three plates at 120 deg with a lattice of
triangles (one behind, two in front), a domed hub with a round hole, a small projector rod in front, and the glass
destination screen (decoGlassScreen01) standing behind the back plate showing the destination icon. The mesh has no
texture: colours from iconGadgetTeleportGreyLabyrinth.png (dark slate plates, grey hub, cyan nodes, the labyrinth
picture: lilac sky, pink clouds, a blue arch).

Geometry: front = south (+Z, toward whoever placed it), 16 texels per block, pad 3 px tall (the block's shape).
Outputs models/block/grey_labyrinth_portal.json + textures/block/grey_labyrinth_portal.png.

Run from the repo root: python -I docs/art_spec_v7/grey_labyrinth_portal/build_portal_block.py [--write]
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
PREVIEW = ROOT / 'build/previews/grey_labyrinth_portal'
WRITE = '--write' in sys.argv
NAME = 'grey_labyrinth_portal'
TEX = 'mcslime:block/' + NAME


def mat(base, step=0.08, n=5, extra=()):
    return vp.Mat(base, step, rim=False, up=0.0, down=0.0, ground=False, n=n, extra=list(extra))


MATS = {
    'plate': mat('#3a4058', 0.07),
    'hub': mat('#7a7f94', 0.08),
    'rod': mat('#2d7fb3', 0.09, extra=['#7ff0f0']),
    'frame': mat('#474b60', 0.07),
}

# (x1, y1, z1, x2, y2, z2, rotation or None). SR2's pad is about 2.8 m across (mesh_telepadOneWay, +-0.8 x 1.75), so the
# plates reach about 22 px from the centre (8, 8): the block itself is the hub, the plates and the screen hang over the
# 3 x 3 around it (GreyLabyrinthPortalBlock checks that space is clear on placement).
PARTS = [
    (0, 0, 0, 16, 3, 16, None),                                                     # 0 hub
    (2, 3, 2, 14, 5, 14, None),                                                     # 1 hub dome (hole in the middle)
    (-2, 0, -13, 18, 2, -1, None),                                                  # 2 back plate (north)
    (6, 2, -12, 10, 4, -10, None),                                                  # 3 screen foot
    (-11, 0, 6, 1, 2, 26, {'angle': 30, 'axis': 'y', 'origin': [-5, 1, 16]}),       # 4 front-left plate (south-west)
    (15, 0, 6, 27, 2, 26, {'angle': -30, 'axis': 'y', 'origin': [21, 1, 16]}),      # 5 front-right plate (south-east)
    (7, 0, 16, 9, 3, 28, None),                                                     # 6 projector rod (south)
    (1, 2, -12, 15, 18, -11, {'angle': -15, 'axis': 'x', 'origin': [8, 2, -11.5]}),  # 7 destination screen
]

# the screen's picture, 6 x 7 inside a 1 px frame (row 0 = top): lilac sky, pink cloud, blue arch
PIC = ['llllll',
       'lbbbbl',
       'b.ll.b',
       'b.ll.b',
       'pbbbbp',
       'pppppp',
       'cppppc']
PIC_COL = {'l': '#c9b8ff', 'b': '#4a86f0', '.': '#e7c8ff', 'p': '#f6bde9', 'c': '#fbe6f6'}


def element(p):
    el = {'from': list(p[:3]), 'to': list(p[3:6]), 'faces': {f: {'texture': '#0'} for f in sb.FACES}}
    if p[6]:
        el['rotation'] = p[6]
    return el


def paint_keys(cv):
    idx = cv.owner
    key = np.full(idx.shape, 'plate', dtype=object)
    key[(idx == 0) | (idx == 1)] = 'hub'
    key[idx == 6] = 'rod'
    key[(idx == 7) | (idx == 3)] = 'frame'
    return key


def extra_steps(cv, key):
    up = cv.nrm[..., 1] > 0.5
    return {'plate': np.where(up, 0, -1), 'hub': np.where(up, 1, -1), 'rod': np.where(up, 1, 0),
            'frame': np.where(up, 1, 0)}


def details(cv, key):
    x, y, z = cv.pos[..., 0], cv.pos[..., 1], cv.pos[..., 2]
    up = cv.nrm[..., 1] > 0.5
    fx, fz = np.floor(x), np.floor(z)
    idx = cv.owner
    pr = MATS['plate'].ramp()
    lattice, dark = tuple(vp.rgb('#59607e')), tuple(pr[0])
    rr, cc, hh, ww = cv.face_rc()
    # plate tops: a lighter rim and a zig-zag of triangles (SR2's welded lattice)
    plates = up & np.isin(idx, [2, 4, 5])
    rim = plates & ((rr == 0) | (cc == 0) | (rr == hh - 1) | (cc == ww - 1))
    cv.fill(lattice, where=rim)
    # SR2's welded truss: a zig-zag of triangles between the rim's long sides
    along = np.where(hh >= ww, rr, cc)
    across = np.where(hh >= ww, cc, rr)
    k = np.maximum(np.minimum(hh, ww) - 3, 1).astype(float)          # the truss spans the plate's width
    P = np.maximum((np.maximum(hh, ww) - 2) // 3, 2).astype(float)    # three triangles along its length
    pos = (along - 1) % (2 * P)
    tri = np.where(pos < P, pos, 2 * P - pos) * k / P
    cv.fill(lattice, where=plates & ~rim & (np.abs(across - 1 - tri) <= np.maximum(0.5, k / P / 2)))
    # hub: a cyan ring round a dark hole on the dome, a lighter rim on the base's top
    dome = up & (idx == 1)
    hole = dome & (fx >= 5) & (fx <= 10) & (fz >= 5) & (fz <= 10)
    cv.fill(tuple(vp.rgb('#7ff0f0')), where=dome & ~hole)
    cv.fill(tuple(vp.rgb('#23263a')), where=hole)
    # rod: cyan lens at its front end
    rod_tip = (idx == 6) & (cv.nrm[..., 2] > 0.5)
    cv.fill(tuple(vp.rgb('#7ff0f0')), where=rod_tip)
    # screen: the destination picture on its front (south) face, 1 px frame
    scr = (idx == 7) & (cv.nrm[..., 2] > 0.3)
    for r, row in enumerate(PIC):
        for c, ch in enumerate(row):
            cv.fill(tuple(vp.rgb(PIC_COL[ch])), where=scr & ((cc - 1) // 2 == c) & ((rr - 1) // 2 == r) & (cc >= 1) & (rr >= 1))
    cv.fill(dark, where=(idx == 7) & (cv.nrm[..., 2] < -0.3))


def bake():
    model = {'parent': 'minecraft:block/block', 'elements': [element(p) for p in PARTS]}
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    key = paint_keys(cv)
    vp.paint(cv, key, 9127, mats=MATS, extra_steps=extra_steps(cv, key), ground_y=-999)
    for k, m in MATS.items():
        sel = cv.mask & (key == k)
        if sel.any():
            cv.snap_to_palette(list(m.ramp()) + [vp.rgb(e) for e in m.extra], where=sel)
    details(cv, key)
    out = sb.write_uvs_back_to_model(model, rects, W, H, TEX, removed)
    out['textures'] = {'portal': TEX, 'particle': TEX}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#portal'
    out['texture_size'] = [W, H]
    return out, cv


def main():
    out, cv = bake()
    tex = cv.to_image()
    print('texture', tex.size)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sb.render_preview(cv, PREVIEW / 'portal_views.png', title='grey labyrinth portal', center=(8.0, 6.0, 8.0), span=52.0, px_per_unit=5)
    if not WRITE:
        return
    tag = datetime.date.today().isoformat() + '_grey_labyrinth_portal'
    for p in (RES / 'textures/block' / (NAME + '.png'), RES / 'models/block' / (NAME + '.json')):
        if p.exists():
            bk = ROOT / '.texture_backups' / tag / p.name
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)
        p.parent.mkdir(parents=True, exist_ok=True)
    tex.save(RES / 'textures/block' / (NAME + '.png'))
    (RES / 'models/block' / (NAME + '.json')).write_text(json.dumps(out, indent=2) + '\n', encoding='utf-8', newline='\r\n')
    print('wrote model + texture')


if __name__ == '__main__':
    main()
