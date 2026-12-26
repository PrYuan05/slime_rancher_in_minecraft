"""Labyrinth windmill blades (labyrinth_windmill_hub), method H (tools/ssbrush_baker.py).

Reference: sr2_resource labyWindmill02_blade.glb (front projection in
docs/art_spec_v7/references/labyrinth_entry/windmill_blade_mesh_front.png) and the deco icon
iconDecorMiniatureWindmill.png:
  - three blades 120 degrees apart, each a thick brass stadium frame (round head) with a cream panel over its inner
    three quarters, the head end left open (openwork);
  - a brass ring hub with a cream disc and a brass cap.
  Mesh ratios (blade tip radius 1.87, frame width 0.62, ring 0.25) scaled to a 3-block tip radius: tip at 46 px,
  frame 16 px wide, rails 3 px, hub ring 7 px.

Outputs (16 texels per block, ppm = 1):
  models/part/labyrinth_windmill_blade.json, models/part/labyrinth_windmill_rotor_hub.json (pixel coords, the rotor
  centre at the origin, blade pointing +Y, front facing -Z); textures/block/labyrinth_windmill_rotor.png (shared);
  models/block/labyrinth_windmill_hub.json (the static axle and wall plate) + textures/block/labyrinth_windmill_hub.png;
  item sprite textures/item/labyrinth_windmill_hub.png. Previews in build/previews/labyrinth_entry/.

Run from the repo root: python -I docs/art_spec_v7/labyrinth_entry/build_windmill.py [--write]
"""
import colorsys
import copy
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
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/labyrinth'))
from materials import tones  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/labyrinth_entry'
WRITE = '--write' in sys.argv
B = 'mcslime:block/'

MATS = {
    # 2026-12-14: the frame now uses the shared Labyrinth brass (labyrinth_brass_* blocks, paint_brass_frame.py: mid
    # #a36c41 .. light #d1a264, shadows red-brown), and the panels are cream like the far windmills in SR2
    # ALl5YeG1MZw t=2080 / t=2159 (pale greige-cream, H 25-45, low saturation; was lilac).
    'gold': vp.Mat(tones('brass_windmill')[3], 0.085, up=0.12, down=0.12, n=7),
    'cream': vp.Mat('#e8dcc2', 0.055, rim=False, up=0.08, down=0.08, ground=False),   # smooth painted panel
}

# (x1, y1, z1, x2, y2, z2, material); blade along +Y from the rotor centre, front face at z = -1.5 .. back z = 1.5
Z0, Z1 = -2, 1          # frame depth 3 px
PZ0, PZ1 = -1, 0        # panel 1 px, set back inside the frame
BLADE = [
    (-4, 6, Z0, 4, 10, Z1, 'gold'),        # neck into the hub ring
    (-8, 10, Z0, -5, 40, Z1, 'gold'),      # rails
    (5, 10, Z0, 8, 40, Z1, 'gold'),
    (-7, 40, Z0, -4, 43, Z1, 'gold'),      # rounded head: corner steps and the head bar
    (4, 40, Z0, 7, 43, Z1, 'gold'),
    (-5, 43, Z0, 5, 46, Z1, 'gold'),
    (-5, 10, PZ0, 5, 32, PZ1, 'cream'),    # panel, round-tipped, leaving the head an open ring (SR2 t=2080)
    (-4, 32, PZ0, 4, 34, PZ1, 'cream'),
]
HZ0, HZ1 = -3, 1
HUB = [
    (-4, -4, HZ0 + 1, 4, 4, HZ1, 'cream'),   # disc
    (-4, 4, HZ0, 4, 7, HZ1, 'gold'),         # ring: four bars and four corner steps
    (-4, -7, HZ0, 4, -4, HZ1, 'gold'),
    (-7, -4, HZ0, -4, 4, HZ1, 'gold'),
    (4, -4, HZ0, 7, 4, HZ1, 'gold'),
    (-6, 4, HZ0, -4, 6, HZ1, 'gold'),
    (4, 4, HZ0, 6, 6, HZ1, 'gold'),
    (-6, -6, HZ0, -4, -4, HZ1, 'gold'),
    (4, -6, HZ0, 6, -4, HZ1, 'gold'),
    (-2, -2, HZ0 - 1, 2, 2, HZ0 + 1, 'gold'),   # front cap
]


def element(spec):
    x1, y1, z1, x2, y2, z2, key = spec
    return {'from': [x1, y1, z1], 'to': [x2, y2, z2], 'faces': {f: {'texture': '#' + key} for f in sb.FACES}}


def bake(specs, seed, name):
    model = {'parent': 'minecraft:block/block', 'elements': [element(s) for s in specs]}
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keys = np.array([specs[r.cube.idx][6] for r in cv.rects], dtype=object)
    keymap = np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')
    # gold: rounded-metal form shading along each bar (rails and ring read as tubes), plus a sheen from the top-left
    gold_steps = vp.form_steps(cv, vp.axis_normals(cv), levels=2, face_weight=0.35)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps={'gold': gold_steps}, ground_y=-999)
    m = keymap == 'gold'
    cv.screen_space_brush((-0.4, 0.5, -1), (0, 20, 0), (-6, 44), (-6, 4), 1.0, (1.0, 0.9, 0.6), opacity=0.4,
                          hardness=0.6, where=m)
    vp.finish(cv, keymap, seed, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + name, removed)
    return out, cv, W, H


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb(h / 360.0, s, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


# static hub block: a bronze axle into the wall and a square wall plate (16x16 texture, 1:1 faces)
AXLE = [hsv(28, .42, .30), hsv(32, .40, .40), hsv(36, .36, .52), hsv(40, .30, .64)]
PLATE = [hsv(262, .20, .24), hsv(266, .18, .31), hsv(270, .15, .39), hsv(276, .12, .47)]


def hub_block_texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    plate = ["32222223", "21111112", "21000012", "21000012", "21000012", "21000012", "21111112", "10000001"]
    for y, row in enumerate(plate):            # wall plate front 8x8 at u0-8 v0-8
        for x, ch in enumerate(row):
            img.putpixel((x, y), PLATE[int(ch)])
    for y in range(8):                         # plate edge 8x1 at u0-8 v8-9
        img.putpixel((y, 8), PLATE[2 if y < 7 else 1])
    # axle side 7x4 at u8-15 v0-4 (along the axle: lit top row, dark under), top/bottom 4x7 at u8-12 v4-11,
    # end 4x4 at u12-16 v4-8
    for y, row in enumerate(["3333332", "2222221", "2121211", "1111100"]):
        for x, ch in enumerate(row):
            img.putpixel((8 + x, y), AXLE[int(ch)])
    for y in range(7):
        for x, ch in enumerate("3221"):
            img.putpixel((8 + x, 4 + y), AXLE[int(ch) - (1 if y == 6 and ch != "1" else 0)])
    for y, row in enumerate(["3322", "3221", "2211", "2110"]):
        for x, ch in enumerate(row):
            img.putpixel((12 + x, 4 + y), AXLE[int(ch)])
    return img


HUB_BLOCK_MODEL = {
    'parent': 'minecraft:block/block',
    'textures': {'hub': B + 'labyrinth_windmill_hub', 'particle': B + 'labyrinth_windmill_hub'},
    'elements': [
        {'from': [4, 4, 15], 'to': [12, 12, 16], 'faces': {
            'north': {'uv': [0, 0, 8, 8], 'texture': '#hub'},
            'east': {'uv': [0, 8, 1, 16], 'texture': '#hub'}, 'west': {'uv': [0, 8, 1, 16], 'texture': '#hub'},
            'up': {'uv': [0, 8, 8, 9], 'texture': '#hub'}, 'down': {'uv': [0, 8, 8, 9], 'texture': '#hub'}}},
        {'from': [6, 6, 8], 'to': [10, 10, 15], 'faces': {
            'north': {'uv': [12, 4, 16, 8], 'texture': '#hub'},
            'east': {'uv': [8, 0, 15, 4], 'texture': '#hub'}, 'west': {'uv': [8, 0, 15, 4], 'texture': '#hub'},
            'up': {'uv': [8, 4, 12, 11], 'texture': '#hub'}, 'down': {'uv': [8, 4, 12, 11], 'texture': '#hub'}}},
    ],
}


def item_sprite(rotor_png):
    """Front view of the rotor drawn from geometry at 16x16: three blades 120 degrees apart (brass frame, cream panel,
    open head) around the brass hub ring; frame edges facing the top-left light one step lighter."""
    import math
    gold = [hsv(19, .62, .50), hsv(26, .60, .64), hsv(32, .55, .78), hsv(38, .44, .90)]   # labyrinth brass ramp
    lil = [hsv(36, .16, .80), hsv(42, .12, .92)]                                          # cream panel
    cx, cy = 8.0, 8.6
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - cx, -(y + 0.5 - cy)
            col = None
            if math.hypot(px, py) <= 2.3:
                r = math.hypot(px, py)
                col = lil[1] if r < 1.0 else (gold[3] if py > 0.5 and px < 0.5 else gold[2] if py > -0.5 else gold[1])
            for a in (90, 210, 330):
                t = math.radians(a)
                ux, uy = math.cos(t), math.sin(t)
                along, perp = px * ux + py * uy, -px * uy + py * ux
                if 2.0 < along <= 7.9 and abs(perp) < 2.0 and not (along > 7.0 and abs(perp) > 1.2):
                    if abs(perp) < 1.0 and along < 7.0:
                        col = lil[0] if along < 5.4 else None          # panel, head left open
                    else:
                        sgn = math.copysign(1, perp)
                        nx, ny = (ux, uy) if along > 7.0 else (-uy * sgn, ux * sgn)
                        d = -0.6 * nx + 0.8 * ny
                        col = gold[3] if d > 0.5 else gold[2] if d > -0.2 else gold[1]
            if col:
                img.putpixel((x, y), col)
    return img


def save_png(img, rel):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    img.resize((img.width * 8, img.height * 8), Image.NEAREST).save(PREVIEW / ('windmill_' + rel.replace('/', '_')))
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


def save_json(obj, rel):
    if not WRITE:
        return
    path = RES / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8')
    print('wrote', rel)


def main():
    name = 'labyrinth_windmill_rotor'
    rotor, cv, W, H = bake(BLADE + HUB, 7301, name)
    n = len(BLADE)
    tex = {'0': B + name, 'particle': B + name}
    blade = {'textures': tex, 'elements': rotor['elements'][:n]}
    hub = {'textures': tex, 'elements': rotor['elements'][n:]}
    img = cv.to_image()
    print('rotor texture', W, 'x', H)
    save_png(img, 'block/' + name + '.png')
    sb.render_preview(cv, PREVIEW / 'windmill_rotor_views.png', title='windmill rotor (one blade + hub)')
    save_json(blade, 'models/part/labyrinth_windmill_blade.json')
    save_json(hub, 'models/part/labyrinth_windmill_rotor_hub.json')
    save_png(hub_block_texture(), 'block/labyrinth_windmill_hub.png')
    save_json(HUB_BLOCK_MODEL, 'models/block/labyrinth_windmill_hub.json')
    save_png(item_sprite(img), 'item/labyrinth_windmill_hub.png')


if __name__ == '__main__':
    main()
