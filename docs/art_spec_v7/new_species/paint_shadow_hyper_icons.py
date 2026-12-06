"""Hand-drawn 16x16 spawn-egg icons for Shadow (unstable grey aura) and Hyper (yellow electric aura + visor)."""
import sys
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[3] / "src/main/resources/assets/mcslime/textures/item"


def hx(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


SHADOW = ({'g': hx('6A7080'), 'G': hx('535A6C'), 'k': hx('0C1322'), 'd': hx('151F37'), 'n': hx('183050'),
           'h': hx('24456E'), 'e': hx('F4F6FA')}, [
    "................",
    "........g.......",
    "..gg...ggG......",
    "..gG.gggggggg...",
    "..ggGkkkkkkGgg..",
    ".gggkhhhhhhkggg.",
    ".gGkhnnnnnnhkGg.",
    ".ggknennnnenkgg.",
    ".ggknennnnenkggg"[:15] + ".",
    ".gGknnneennnkGg.",
    "..gkdnnnnnndkgg.",
    ".ggkddddddddkgg.",
    "..ggkddddddkgg..",
    "..gGgkkkkkkgGg..",
    "....gggGgggg....",
    "................",
])

HYPER = ({'y': hx('FFE433'), 'Y': hx('FFF6A0'), 'o': hx('C25410'), 'b': hx('FFA024'), 'B': hx('FFBC4C'),
          'h': hx('FFFFFF'), 'v': hx('5A3420'), 'V': hx('2E1E16'), 's': hx('FFFFFF'), 'e': hx('141414'),
          'm': hx('1E1410'), 'r': hx('8A1A1A')}, [
    "................",
    ".Y.......yy.....",
    ".yy..yyyyyyy.V..",
    "..yYyyooooooyVy.",
    "..yyoBBhhBBBoVy.",
    ".yyoBBBBBBBBVVy.",
    ".yYovvbbbbbVVoy.",
    ".yyovsvvvbVVVoy.",
    ".yyobvsvevVeVoY.",
    ".Yyobbvvvvvbboy.",
    ".yyobbbbmmmbboy.",
    ".yyobbbbbrbbboy.",
    "..yyoobbbbbbooy.",
    "..yYyyooooooyy..",
    "....yyyyYyyy....",
    "................",
])


def paint(spec):
    pal, rows = spec
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.':
                im.putpixel((x, y), pal[c])
    # white sticker outline like the other slime icons
    px = im.load()
    edge = []
    for y in range(16):
        for x in range(16):
            if px[x, y][3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and px[x + dx, y + dy][3] > 0
                                        and px[x + dx, y + dy] != (255, 255, 255, 254)
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                edge.append((x, y))
    for x, y in edge:
        px[x, y] = (255, 255, 255, 255)
    return im


if __name__ == '__main__':
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    for name, spec in (('shadow', SHADOW), ('hyper', HYPER)):
        paint(spec).save(out / f'{name}_slime_spawn_egg.png')
    print('ok')
