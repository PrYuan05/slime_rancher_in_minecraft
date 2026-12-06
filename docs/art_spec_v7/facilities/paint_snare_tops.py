"""Paints gordo_snare_<tier>_top.png: the frame seen from above (metal rim, post caps, plank tray floor), so the
top faces stop reusing the side-view stripes of gordo_snare_<tier>.png. Colours come from each tier's side texture."""
from PIL import Image
import os
T = 'src/main/resources/assets/mcslime/textures/block/'
for tier in ['novice', 'advanced', 'master']:
    side = Image.open(T + 'gordo_snare_%s.png' % tier).convert('RGB')
    g = lambda x, y: side.getpixel((x, y)) + (255,)
    trimD, trimL = g(5, 0), g(5, 1)
    trimDD = tuple(int(c * 0.72) for c in trimD[:3]) + (255,)
    bodyL, body, bodyD, bodyDD = g(0, 2), g(5, 3), g(5, 5), g(5, 15)
    im = Image.new('RGBA', (16, 16), bodyDD)
    px = im.load()
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            if edge <= 2:                       # rim: rails on top of the frame
                if (x <= 2 or x >= 13) and (y <= 2 or y >= 13):   # post caps
                    if x in (0, 15) or y in (0, 15): c = bodyDD
                    elif (x in (1, 13)) and (y in (1, 13)): c = bodyL   # lit corner of the cap
                    elif (x in (2, 14)) and (y in (2, 14)): c = bodyD
                    else: c = body
                elif edge == 0: c = trimDD
                elif edge == 1: c = trimL if (y == 1 or x == 1) else trimD
                else: c = trimD if (y == 2 or x == 2) else trimDD
            else:                               # tray floor: planks along x, seams every 3 rows
                r = (y - 3) % 3
                c = bodyD if r == 2 else (body if r == 1 else bodyL)
                joint = 7 if ((y - 3) // 3) % 2 == 0 else 10
                if x == joint and r != 2: c = bodyD
                if x == 12 and r != 2: c = bodyD                     # shade next to the bottom-right rail
                if y == 12: c = bodyDD
            px[x, y] = c
    im.save(T + 'gordo_snare_%s_top.png' % tier)
    print('wrote', tier)
