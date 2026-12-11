"""burst_halo.png: the soft round glow of a bursting Gordo (reviewer, #82).

32 x 32 like vanilla particle/flash.png, but alpha falls from 0.6 at the centre to exactly 0 on the inscribed circle
(smoothstep falloff) and stays 0 outside it, so the quad's square never shows, even on snow. Near-white (not pure
#FFFFFF): the species colour is put on in code (setColor).
"""
import os, sys
from PIL import Image

out = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/mcslime/textures/particle/burst_halo.png"
N, R = 32, 15.5
img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
for y in range(N):
    for x in range(N):
        d = ((x + 0.5 - N / 2) ** 2 + (y + 0.5 - N / 2) ** 2) ** 0.5 / R
        if d >= 1.0:
            continue
        e = 1.0 - d
        a = 0.6 * e * e * (3 - 2 * e)
        img.putpixel((x, y), (252, 250, 244, round(a * 255)))
os.makedirs(os.path.dirname(out), exist_ok=True)
img.save(out)
print(out, "centre", img.getpixel((16, 16)), "rim", img.getpixel((16, 0)), "corner", img.getpixel((0, 0)))
