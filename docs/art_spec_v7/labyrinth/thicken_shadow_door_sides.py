"""Shadow door side pillars (user 2026-12-19: 「這兩側面也修一下」, 「側面還是要補柱子」, 「要符合他厚度再牆壁厚的門
(門掉了後還要保留」): the temple and gem doors' outer columns (cells 1, 6, ... and 5, 10, ...) carry a 3 px Sky
pilaster over the picture's frame band, as deep as the block (the wall's front layer); the layout sets pilaster blocks
behind it in a two-thick gate wall. The pillar is in the open models too, so it stays when the door has gone
(ShadowSundialDoorBlock keeps its box as the open shape). Faces 1:1 on the pilaster texture (16 texel a block); the
outer face is culled against the wall, the top against the arch. Re-run safe: any earlier "jamb" element is replaced.
Writes CRLF, indent 2.
The gem door has a stone arch as deep as the wall of its own since 2026-12-24 (build_shadow_doors.py): only the temple's is done here."""
import json, glob, os, re
D = os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'models', 'block')
W = 3   # pillar width, px (8 made the way in too narrow: user 2026-12-19 「裡面有點窄」)
for p in sorted(glob.glob(os.path.join(D, 'shadow_sundial_door_*.json'))):
    m = re.match(r'shadow_sundial_door_(temple)(_open)?_(\d+)\.json$', os.path.basename(p))
    if not m: continue
    part = int(m.group(3)); col, row = (part - 1) % 5, (part - 1) // 5
    if col not in (0, 4): continue
    model = json.load(open(p, encoding='utf-8'))
    model['elements'] = [e for e in model['elements'] if e.get('name') != 'jamb']
    model['textures']['pilaster'] = 'mcslime:block/labyrinth_sky_pilaster'
    model['textures']['pilaster_top'] = 'mcslime:block/labyrinth_sky_pilaster_top'
    x0, x1, outer, inner = (0, W, 'west', 'east') if col == 0 else (16 - W, 16, 'east', 'west')
    faces = {'north': {'uv': [16 - x1, 0, 16 - x0, 16], 'texture': '#pilaster', 'cullface': 'north'},
             'south': {'uv': [x0, 0, x1, 16], 'texture': '#pilaster', 'cullface': 'south'},
             outer: {'uv': [0, 0, 16, 16], 'texture': '#pilaster', 'cullface': outer},
             inner: {'uv': [0, 0, 16, 16], 'texture': '#pilaster'},
             'up': {'uv': [x0, 0, x1, 16], 'texture': '#pilaster_top', 'cullface': 'up'}}
    if row == 5: faces['down'] = {'uv': [x0, 0, x1, 16], 'texture': '#pilaster_top', 'cullface': 'down'}
    model['elements'].append({'name': 'jamb', 'from': [x0, 0, 0], 'to': [x1, 16, 16], 'faces': faces})
    open(p, 'w', encoding='utf-8', newline='').write(json.dumps(model, indent=2).replace('\n', '\r\n') + '\r\n')
