"""The pictures of the two steel gates in the hand and the inventory: python -X utf8 -I docs/art_spec_v7/waterworks/paint_ww_gate_icons.py [picture to look at]
16 x 16, light from the upper left, the tones of paint_ww_stones.py's steel with its green patina."""
import sys
from PIL import Image
TONES = {'.': (0, 0, 0, 0), 'o': (31, 42, 47, 255), 'D': (49, 68, 70, 255), 'M': (66, 93, 90, 255), 'L': (86, 118, 109, 255), 'H': (116, 149, 133, 255)}
GREAT = '''
................
....oooooooo....
..ooHHHLLLMMoo..
.oHHLooooooMMDo.
.oHLoL.L..M.oDo.
oHLoL.L..M.MoMDo
oHLoL.L..M.MoMDo
oHLoL.L..M.MoMDo
oHLoL.L..M.MoMDo
oHLoL.L..M.MoMDo
oHLHHoL..MoMMMDo
oHLoLHL..MMDoMDo
oHLoLLL..MMDoMDo
oHHLLLLLMMMMMMDo
oDDDDDDDDDDDDDDo
.oooooooooooooo.
'''
SMALL = '''
................
................
.....oooooo.....
...ooHHHLLMoo...
..oHHLooooMMDo..
..oHoLoHMoMoDo..
.oHLoLLHMMMoMDo.
.oHLoL.LM.MoMDo.
.oHLoL.LM.MoMDo.
.oHLHHoLMoMMMDo.
.oHLoLHLMMDoMDo.
.oHLoLLLMMDoMDo.
.oHHLLLLMMMMMDo.
.oDDDDDDDDDDDDo.
..oooooooooooo..
................
'''
shots = []
for name, rows in (('waterworks_gate', GREAT), ('waterworks_gate_small', SMALL)):
    rows = rows.split()
    assert len(rows) == 16 and {len(r) for r in rows} == {16}, [(i, len(r)) for i, r in enumerate(rows)]
    im = Image.new('RGBA', (16, 16))
    im.putdata([TONES[c] for r in rows for c in r])
    im.save(f'src/main/resources/assets/mcslime/textures/item/{name}.png')
    shots.append(im)
if len(sys.argv) > 1:
    look = Image.new('RGBA', (660, 330), (139, 139, 139, 255))
    for i, im in enumerate(shots):
        big = im.resize((320, 320), Image.NEAREST)
        look.paste(big, (5 + 330 * i, 5), big)
    look.save(sys.argv[1])
