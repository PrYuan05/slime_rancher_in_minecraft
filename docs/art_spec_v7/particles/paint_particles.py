"""The mod's own particle textures (8x8 pixel art, several frames each) + particle JSONs.

Run:  python3 docs/art_spec_v7/particles/paint_particles.py
"""
import json
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
TEX = os.path.join(ROOT, 'src/main/resources/assets/mcslime/textures/particle')
JSN = os.path.join(ROOT, 'src/main/resources/assets/mcslime/particles')
PREVIEW = os.path.join(os.path.dirname(__file__), 'particles_preview.png')


def hx(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def frame(rows, pal):
    im = Image.new('RGBA', (8, 8), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != '.':
                im.putpixel((x, y), pal[ch])
    return im


P = {
    # suction air streak: a curved stroke, bright head, fading tail
    'vac_swirl': ({'W': hx('F2FBFF', 235), 'c': hx('BFE6F7', 190), 't': hx('8FC8E8', 120)}, [
        ["........", "........", "...ccW..", "..t...W.", ".t......", ".t......", "........", "........"],
        ["........", "....cW..", "..tc..W.", ".t......", ".t......", "........", "........", "........"],
        ["........", "........", "....cWW.", "..tc....", ".t......", "........", "........", "........"],
    ]),
    'ember': ({'Y': hx('FFF2A0'), 'o': hx('FFA22A'), 'r': hx('E2531E', 220)}, [
        ["........", "........", "...o....", "..oYo...", "...or...", "........", "........", "........"],
        ["........", "........", "........", "...Yo...", "...r....", "........", "........", "........"],
        ["........", "........", "........", "...o....", "........", "........", "........", "........"],
    ]),
    'boom_spark': ({'Y': hx('FFF6B8'), 'o': hx('FFC23A'), 'r': hx('FF7A2A', 220)}, [
        ["........", "...o....", "...o....", ".ooYoo..", "...o....", "...o....", "........", "........"],
        ["........", "........", "...r....", "..rYr...", "...r....", "........", "........", "........"],
    ]),
    'shockwave': ({'o': hx('FFD27A', 200), 'r': hx('FF8A3A', 150)}, [
        ["..oooo..", ".o....o.", "o......o", "o......o", "o......o", "o......o", ".o....o.", "..oooo.."],
        ["..rrrr..", ".r....r.", "r......r", "r......r", "r......r", "r......r", ".r....r.", "..rrrr.."],
    ]),
    'rad_mote': ({'G': hx('E6FFB0'), 'g': hx('8CFF3A', 230), 'd': hx('3ACB2A', 150)}, [
        ["........", "........", "...d....", "..dgd...", ".dgGgd..", "..dgd...", "...d....", "........"],
        ["........", "........", "........", "...g....", "..gGg...", "...g....", "........", "........"],
    ]),
    'crystal_glint': ({'W': hx('F4FDFF'), 'c': hx('7EE8FF', 230), 'p': hx('B8A8FF', 200)}, [
        ["........", "........", "........", "...W....", "........", "........", "........", "........"],
        ["........", "........", "...c....", "..cWc...", "...c....", "........", "........", "........"],
        ["...p....", "...c....", "...c....", "pccWccp.", "...c....", "...c....", "...p....", "........"],
    ]),
    'petal': ({'Y': hx('FFE36A'), 'y': hx('F7C21E'), 'o': hx('E89A10')}, [
        ["........", "........", "...Yy...", "..YYyo..", "...yo...", "........", "........", "........"],
        ["........", "........", "..Yy....", "..yYyy..", "....yo..", "........", "........", "........"],
    ]),
    # dervish wind: a long curling streak (bright head, fading lilac tail)
    'wind': ({'W': hx('FBF6FF', 230), 'l': hx('DCC6F4', 190), 'd': hx('B496DC', 130)}, [
        ["........", "........", "......lW", "....ll..", "..dl....", ".d......", "d.......", "........"],
        ["........", ".......W", ".....ll.", "...ll...", "..d.....", ".d......", "........", "........"],
        ["........", "........", ".....lW.", "...ll...", ".dd.....", "........", "........", "........"],
    ]),
    'quantum': ({'W': hx('FFF9C8'), 'y': hx('F2C22A', 230), 'o': hx('C2861A', 170)}, [
        ["........", "........", "...y....", "..yWy...", "...y....", "........", "........", "........"],
        ["........", "...o....", "..oyo...", ".oyWyo..", "..oyo...", "...o....", "........", "........"],
        ["...o....", "........", "........", "o..W..o.", "........", "........", "...o....", "........"],
    ]),
    'dream': ({'z': hx('E8D8FF'), 'p': hx('B89AF0', 220)}, [
        ["........", ".zzzz...", "....z...", "...z....", "..z.....", ".zzzz...", "........", "........"],
        ["........", "........", "..ppp...", ".p...p..", ".p...p..", "..ppp...", "........", "........"],
    ]),
    'honey_drip': ({'Y': hx('FFD86A'), 'h': hx('F0A81E'), 'd': hx('B86E10')}, [
        ["........", "...h....", "...h....", "..hYh...", "..hhd...", "...d....", "........", "........"],
        ["........", "........", "...h....", "..hYh...", "..hhd...", "...d....", "........", "........"],
    ]),
    'glow': ({'W': hx('FFFBE0'), 'y': hx('FFF0A0', 200), 'd': hx('E8D080', 110)}, [
        ["........", "........", "...d....", "..dyd...", ".dyWyd..", "..dyd...", "...d....", "........"],
        ["........", "........", "........", "...y....", "..yWy...", "...y....", "........", "........"],
    ]),
    'feather': ({'W': hx('F6F2EA'), 'g': hx('D8D0C2'), 'q': hx('A89A88')}, [
        ["......W.", ".....WW.", "....WWg.", "...WWg..", "..WWg...", ".gWg....", ".q......", "q......."],
    ]),
    # Vacpack water spray: a dense clump of droplets that breaks up as it flies
    'water_spray': ({'o': hx('2E6FB8'), 'b': hx('5EB8F2'), 'l': hx('A8E4FF'), 'W': hx('F2FCFF')}, [
        ["..oooo..", ".obllbo.", "obllWlbo", "oblWWlbo", "obblllbo", "obbbblbo", ".obbbbo.", "..oooo.."],
        [".ooo....", "oblWo...", "obllbo..", ".obbo.oo", "..oo.olo", "....obbo", "....oboo", ".....o.."],
        ["........", ".oo.....", "oWbo..o.", ".oo..olo", "......o.", "..oo....", ".oblo...", "..oo...."],
        ["........", "........", "..o.....", ".olo..o.", "..o..olo", "......o.", "...o....", "........"],
    ]),
    # Hyper: a small jagged electric spark (bright yellow core, orange edge)
    'spark': ({'W': hx('FFFBD0'), 'y': hx('FFE23A', 235), 'o': hx('FF9A1E', 200)}, [
        ["........", "....o...", "...oy...", "..oyW...", "...yWyo.", "....yo..", "....o...", "........"],
        ["........", "........", "..o.....", "..yoo...", "...WyyO.".replace('O','o'), "....oy..", ".....o..", "........"],
    ]),
    # Shadow: a dark curling wisp of smoke with a violet rim
    'wisp': ({'k': hx('0A0612', 230), 'v': hx('2C2248', 200), 'p': hx('5A4C86', 140)}, [
        ["........", "...pp...", "..pvvp..", ".pvkkvp.", ".pvkkvp.", "..pvvp..", "...pp...", "........"],
        ["........", "........", "...pp...", "..pvvp..", "..pvkp..", "...pp...", "........", "........"],
        ["........", "........", "........", "...pp...", "..pvp...", "...p....", "........", "........"],
    ]),
    # Sloomber: a soft fluffy cloud puff (white core, lilac rim) that fills the gaps between the cloud balls
    'cloud': ({'W': hx('FFFFFF', 235), 'z': hx('F2E6FF', 215), 'p': hx('D9BFF5', 170), 'r': hx('C4A6E8', 110)}, [
        ["........", "..rppr..", ".rpzzpr.", "rpzWWzpr", "rpzWWzpr", ".rpzzpr.", "..rppr..", "........"],
        ["........", ".rppr...", "rpzzzpr.", "rpzWWzpr", ".rpzWzp.", "..rpzpr.", "...rpr..", "........"],
        ["........", "...rppr.", ".rpzzzpr", ".pzWWzpr", ".rpzWzp.", "..rpzpr.", "..rrpr..", "........"],
    ]),
    # grey-scale jelly droplet, tinted by the species colour at runtime
    'goo': ({'W': hx('FFFFFF'), 'l': hx('E6E6E6'), 'm': hx('BEBEBE'), 'd': hx('8C8C8C')}, [
        ["........", "........", "...ll...", "..lWml..", "..lmmd..", "...dd...", "........", "........"],
        ["........", "........", "........", "...lm...", "..lmmd..", "...dd...", "........", "........"],
    ]),
}


def main():
    os.makedirs(TEX, exist_ok=True)
    os.makedirs(JSN, exist_ok=True)
    sheet = Image.new('RGBA', (len(P) * 4 * 36, 40), (44, 46, 56, 255))
    col = 0
    for name, (pal, frames) in P.items():
        ids = []
        for i, rows in enumerate(frames):
            im = frame(rows, pal)
            im.save(os.path.join(TEX, f'{name}_{i}.png'))
            ids.append(f'mcslime:{name}_{i}')
            sheet.alpha_composite(im.resize((32, 32), Image.NEAREST), (col * 36 + 2, 4))
            col += 1
        col += 1
        with open(os.path.join(JSN, name + '.json'), 'w') as f:
            json.dump({'textures': ids}, f, indent=2)
    sheet = sheet.crop((0, 0, col * 36, 40))
    sheet.save(PREVIEW)
    print('wrote', len(P), 'particles')


if __name__ == '__main__':
    main()
