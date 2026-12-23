"""Radiant beam textures (user-approved sheet, 2026-12-23).  python -I build_beam.py [--check]

Step 0 card
  What:    light, not a surface: a yellow core running along an orange glow (SR2's energy beam).
  Shape:   radiant_beam.png 256x128, 16 strips of 16 px across the beam; along it 128 px repeat every 8 blocks (16 px a block).
           strips 0-3: a linked beam from its end to its middle; strips 4-15: an open beam from the lens to its far end.
           radiant_beam_spots.png 128x64: left the ring where a beam takes hold, right the glow on a wall.
  Colours: core #ffed5c -> #ffc254, glow #ff9947 -> #f25c4d (redder with distance). No black, no outline.
  Rules:   sizes are powers of two; the core never touches a strip's rim; the pattern repeats without a seam.
"""
import math, os, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), *['..'] * 3, 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'environment')


def lerp(t, keys):
    for (a, x), (b, y) in zip(keys, keys[1:]):
        if t <= b: return x + (y - x) * max(0, t - a) / (b - a)
    return keys[-1][1]


def mix(a, b, r): return [x + (y - x) * r for x, y in zip(a, b)]


def px(rgb, a): return tuple(round(255 * c) for c in rgb) + (round(255 * a),)


def beam():
    im = Image.new('RGBA', (256, 128))
    for strip in range(16):
        if strip < 4:
            t = (strip + .5) / 8
            red, glow, core = lerp(t, [(0, 0), (.5, .55)]), lerp(t, [(0, .62), (.5, .42)]), 1
        else:
            t = (strip - 4 + .5) / 12
            red, glow, core = lerp(t, [(0, 0), (.67, 1), (1, 1)]), lerp(t, [(0, .62), (.33, .58), (.78, .50), (1, .45)]), lerp(t, [(0, 1), (.6, .9), (1, .75)])
        outer = mix((1, .60, .28), (.95, .36, .30), red)
        inner = mix((1, .93, .36), (1, .62, .30), .55 * red)
        for y in range(128):
            s = y / 16
            dash = .62 * abs(math.sin(math.pi * s / 8)) ** .8 + .38 * abs(math.sin(math.pi * s / 4 + 1))
            half = .10 + .36 * min(1, max(0, dash - .2))
            for x in range(16):
                q = (x + .5) / 8 - 1
                if abs(q - .10 * math.sin(math.pi * s / 4)) < half: im.putpixel((strip * 16 + x, y), px(inner, .95 * core))
                else: im.putpixel((strip * 16 + x, y), px(outer, glow * (.55 if abs(q) > .9 else 1)))
    return im


def spots():
    im = Image.new('RGBA', (128, 64), (255, 217, 107, 0))
    for y in range(64):
        for x in range(64):
            q = math.hypot((x + .5) / 32 - 1, (y + .5) / 32 - 1)
            im.putpixel((x, y), px((1, .93, .60), 1 if .86 < q < .98 else 0))
            # the glow is 1.1 blocks across: 16 px of it, each 4 px of the file
            g = math.hypot((x // 4 + .5) / 8 - 1, (y // 4 + .5) / 8 - 1)
            im.putpixel((64 + x, y), px((1, .85, .42), max(0, 1 - g) ** 1.3))
    return im


bad = 0
for name, im in (('radiant_beam', beam()), ('radiant_beam_spots', spots())):
    path = os.path.join(OUT, name + '.png')
    if '--check' in sys.argv:
        same = os.path.exists(path) and Image.open(path).convert('RGBA').tobytes() == im.tobytes()
        print(name, 'ok' if same else 'DIFFERS')
        bad += not same
    else:
        im.save(path)
        print('wrote', name, im.size)
sys.exit(bad)
