"""#93 round 12: the see-through veil in an exit gate's empty doorway (user: 「看的到一點傳送門」).

16 x 16 per block, 16 animation frames: a faint lavender-white film (alpha ~40/255) with soft vertical shimmer
streaks rising through it and a few brighter motes. Tiles seamlessly up and across the 3 x 5 doorway, so every door
block uses the whole texture. Run: python -I docs/art_spec_v7/labyrinth/paint_warp_veil.py
"""
import math
import pathlib
from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime/textures/block/labyrinth_warp_veil.png'
N = 16
img = Image.new('RGBA', (16, 16 * N))
for f in range(N):
    for y in range(16):
        for x in range(16):
            # two streak families, periodic in x over 16 and in (y + f) over 16, so blocks and frames tile
            s1 = 0.5 + 0.5 * math.sin(2 * math.pi * (x / 8 + (y + f) / 16))
            s2 = 0.5 + 0.5 * math.sin(2 * math.pi * (x / 16 * 3 - (y + 2 * f) / 16))
            v = (s1 * s2) ** 2
            a = int(34 + 70 * v)
            c = (int(222 + 26 * v), int(206 + 34 * v), 255)
            img.putpixel((x, 16 * f + y), c + (a,))
    for k in range(3):   # motes rising one pixel per frame
        mx, my = (5 * k + 3) % 16, (11 * k + 15 - f) % 16
        img.putpixel((mx, 16 * f + my), (255, 246, 255, 150))
img.save(OUT)
print('wrote', OUT)
