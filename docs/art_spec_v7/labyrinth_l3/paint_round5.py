"""#91 round 5: the warp portal's door of light, for the placed-brick gate (user, relayed: 「太小了起碼五格高的拱門所以是實際的方塊拱門」).

The gate itself is real blocks placed by the chunk generator (LabyrinthLayout.Warp#gate: lilac brick columns with
indigo plinth / capital bands, an indigo brick door frame, a lilac lintel and stepped stair crown). This script paints
only what fills its doorway: the animated door of light (13 blocks, 3 wide x 4 rows plus a one-wide top) and the
keystone gem over it.

Material Brief
--------------
1. SR2's Grey Labyrinth teleporter door (docs/sr2_recon/frames/gl_27700.jpg): a tall glowing doorway under a stepped
   round arch, a bright rim, a pale core, a gem keystone above. Same violet / cyan as the round-3 pads under it.
2. Light, not matter: a slow violet spiral with a cyan-white heart, a glowing lilac rim along the arch; outside the
   arch, inside the brick frame, a dark indigo recess (opaque) so the door reads as one stepped arch of light.
   80% violet, 20% cyan focus; the keystone a faceted cyan gem in a 1 px indigo bezel.
3. Real: a whirlpool seen face-on / a nebula's spiral; a cut aquamarine cabochon for the keystone.
4. Vanilla: block/nether_portal.png (a portal plane drawn in the middle of each block, animated, translucent) and
   block/end_portal_frame_top.png's eye (gem in a bezel). Texel density 16 per block: the door is one 48 x 80 picture
   drawn across its 13 blocks (square 128 x 128 frames, 8 of them).

Run from the project root: python -I <this file>.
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

RECESS = [(28, 22, 58), (35, 28, 74), (46, 37, 96)]
SWIRL = [(52, 34, 120), (92, 60, 184), (140, 100, 232), (186, 150, 246), (150, 226, 242), (226, 252, 255)]
RIM = (214, 184, 252)
GEM = [(35, 28, 74), (63, 198, 216), (111, 226, 234), (156, 246, 244), (216, 255, 252)]
FW, FH, FRAMES = 128, 128, 8


def h2(x, y, s=0):
    v = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFF) / 65535.0


def inside(x, y):
    """The door's stepped round arch on the 48 x 80 picture (y down; rows 0-15 are the one-wide top block)."""
    cx = abs(x + 0.5 - 24)
    if y >= 32:
        return 1 <= x <= 46
    if y >= 12:      # shoulders curving in to the top block's full width (only the top block is door above row 16)
        if y < 16:
            return cx <= 8
        dx, dy = max(0.0, cx - 8), 34 - (y + 0.5)
        return (dx / 15.5) ** 2 + (dy / 18.5) ** 2 <= 1
    t = (12 - (y + 0.5)) / 11.5      # the round crown in the top block
    return t < 1 and cx <= 8 * math.sqrt(1 - t * t)


def door_frame(ph):
    img = Image.new('RGBA', (FW, FH), CLEAR)
    for y in range(80):
        for x in range(48):
            if not inside(x, y):
                k = h2(x // 2, y // 2, 3)
                img.putpixel((x, y), RECESS[0 if k < 0.55 else 1 if k < 0.9 else 2] + (255,))
                continue
            if any(not inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                   if 0 <= x + dx < 48 and 0 <= y + dy < 80):
                img.putpixel((x, y), RIM + (255,))
                continue
            u, v = (x + 0.5 - 24) / 23, (y + 0.5 - 46) / 34
            r = math.hypot(u, v)
            a = math.atan2(v, u)
            arm = 0.5 + 0.5 * math.cos(3 * a + 7 * r - ph)
            core = max(0.0, 1 - r / 0.3)
            k = min(0.999, 0.12 + 0.55 * arm * max(0.0, 1 - r) + 0.95 * core)
            img.putpixel((x, y), SWIRL[int(k * len(SWIRL))] + (int(205 + 50 * max(arm, core)),))
    return img


def door_sheet():
    sheet = Image.new('RGBA', (FW, FH * FRAMES), CLEAR)
    for f in range(FRAMES):
        sheet.paste(door_frame(f * 2 * math.pi / FRAMES), (0, f * FH))
    return sheet


def keystone():
    img = Image.new('RGBA', (16, 16), GEM[0] + (255,))
    for y in range(1, 15):
        for x in range(1, 15):
            u, v = (x + 0.5 - 8) / 7, (y + 0.5 - 8) / 7
            k = 2.6 - 1.4 * (u + v) * 0.5 - 1.2 * max(abs(u), abs(v)) + 0.3 * (h2(x // 2, y // 2, 9) - 0.5)
            img.putpixel((x, y), GEM[max(1, min(4, round(k)))] + (255,))
    return img


def save_json(path, data):
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


def part_model(p):
    if p == 12:
        col, y0 = 1, 0
    else:
        col, y0 = p % 3, (4 - p // 3) * 16      # rows from the floor: part row 0 is the picture's bottom block
    ku, kv = 16 / FW, 16 / FH
    u0, u1, v0, v1 = col * 16 * ku, (col + 1) * 16 * ku, y0 * kv, (y0 + 16) * kv
    face = lambda uv: {'uv': [round(c, 4) for c in uv], 'texture': '#d'}
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
            'textures': {'d': 'mcslime:block/labyrinth_warp_door', 'particle': 'mcslime:block/labyrinth_warp_door'},
            'elements': [{'from': [0, 0, 8], 'to': [16, 16, 8], 'shade': False, 'light_emission': 15,
                          # both faces sample the picture tied to world x, so it reads the same from either side
                          'faces': {'south': face([u0, v0, u1, v1]), 'north': face([u1, v0, u0, v1])}}]}


def main():
    door_sheet().save(TEX / 'labyrinth_warp_door.png')
    (TEX / 'labyrinth_warp_door.png.mcmeta').write_text(
        json.dumps({'animation': {'frametime': 3}}, indent=2) + '\n', encoding='utf-8')
    keystone().save(TEX / 'labyrinth_warp_keystone.png')
    for p in range(13):
        save_json(MOD / f'labyrinth_warp_door_{p}.json', part_model(p))
    save_json(MOD / 'labyrinth_warp_keystone.json', {
        'parent': 'minecraft:block/cube_all', 'textures': {'all': 'mcslime:block/labyrinth_warp_keystone'},
        'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'light_emission': 15, 'faces': {
            d: {'uv': [0, 0, 16, 16], 'texture': '#all', 'cullface': d} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}]})
    variants = {}
    for axis, y in (('x', 0), ('z', 90)):
        for p in range(14):
            m = 'mcslime:block/labyrinth_warp_keystone' if p == 13 else f'mcslime:block/labyrinth_warp_door_{p}'
            variants[f'axis={axis},part={p}'] = {'model': m, **({'y': y} if y and p != 13 else {})}
    save_json(BS / 'labyrinth_warp_light.json', {'variants': variants})
    # preview: the door's first frame as it stands, with the keystone over it
    fr = door_frame(0).crop((0, 0, 48, 80))
    prev = Image.new('RGBA', (48, 96), (30, 26, 40, 255))
    prev.paste(keystone(), (16, 0))
    prev.alpha_composite(fr.crop((16, 0, 32, 16)), (16, 16))
    prev.alpha_composite(fr.crop((0, 16, 48, 80)), (0, 32))
    prev.resize((192, 384), Image.NEAREST).save(PREV / 'round5_preview.png')


if __name__ == '__main__':
    main()
